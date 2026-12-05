package com.example.rbpolab1.service;

import com.example.rbpolab1.model.Shipment;
import com.example.rbpolab1.repository.ShipmentAssignmentRepository;
import com.example.rbpolab1.repository.ShipmentRepository;
import com.example.rbpolab1.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class ShipmentService {

    private final ShipmentRepository shipmentRepository;
    private final UserRepository userRepository;
    private final ShipmentAssignmentRepository assignmentRepository;
    private final RouteCapacityService capacity;

    public ShipmentService(
            ShipmentRepository shipmentRepository,
            UserRepository userRepository,
            ShipmentAssignmentRepository assignmentRepository,
            RouteCapacityService capacity) {
        this.shipmentRepository = shipmentRepository;
        this.userRepository = userRepository;
        this.assignmentRepository = assignmentRepository;
        this.capacity = capacity;
    }

    public List<Shipment> findAll() {
        return shipmentRepository.findAll();
    }

    public Shipment findById(Long id) {
        return shipmentRepository.findById(id)
                .orElseThrow(() ->
                        new NoSuchElementException("Shipment not found"));
    }

    public Shipment create(Long senderId, String address,
                           BigDecimal weight, String status) {
        synchronized (DataWriteLock.LOCK) {
            validateSender(senderId);
            String validAddress = validateAddress(address);
            validateWeight(weight);

            String validStatus = validateStatus(
                    status == null ? "CREATED" : status
            );

            Shipment shipment = new Shipment(
                    null,
                    senderId,
                    validAddress,
                    weight,
                    validStatus,
                    Instant.now()
            );

            return shipmentRepository.save(shipment);
        }
    }

    public Shipment update(Long id, Long senderId,
                           String address, BigDecimal weight,
                           String status) {
        synchronized (DataWriteLock.LOCK) {
            Shipment existingShipment = findById(id);

            Long updatedSenderId = senderId == null
                    ? existingShipment.getSenderId() : senderId;

            String updatedAddress = address == null
                    ? existingShipment.getAddress() : address;

            BigDecimal updatedWeight = weight == null
                    ? existingShipment.getWeight() : weight;

            String updatedStatus = status == null
                    ? existingShipment.getStatus() : status;

            validateSender(updatedSenderId);
            updatedAddress = validateAddress(updatedAddress);
            validateWeight(updatedWeight);
            updatedStatus = validateStatus(updatedStatus);
            capacity.validateShipmentWeight(id, updatedWeight);

            Shipment updatedShipment = new Shipment(
                    id,
                    updatedSenderId,
                    updatedAddress,
                    updatedWeight,
                    updatedStatus,
                    existingShipment.getCreatedAt()
            );

            return shipmentRepository.save(updatedShipment);
        }
    }

    public void delete(Long id) {
        synchronized (DataWriteLock.LOCK) {
            findById(id);

            if (assignmentRepository.existsByShipmentId(id)) {
                throw new IllegalStateException(
                        "Cannot delete a shipment with assignments"
                );
            }

            shipmentRepository.deleteById(id);
        }
    }

    private void validateSender(Long senderId) {
        if (senderId == null || senderId <= 0) {
            throw new IllegalArgumentException(
                    "Valid senderId is required"
            );
        }

        if (!userRepository.existsById(senderId)) {
            throw new NoSuchElementException("Sender not found");
        }
    }

    private String validateAddress(String address) {
        if (address == null || address.isBlank()) {
            throw new IllegalArgumentException("Address is required");
        }

        return address.trim();
    }

    private void validateWeight(BigDecimal weight) {
        if (weight == null || weight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Weight must be positive");
        }
    }

    private String validateStatus(String status) {
        Set<String> allowedStatuses = Set.of(
                "CREATED", "IN_TRANSIT", "DELIVERED"
        );

        if (!allowedStatuses.contains(status)) {
            throw new IllegalArgumentException(
                    "Status must be CREATED, IN_TRANSIT or DELIVERED"
            );
        }

        return status;
    }
}