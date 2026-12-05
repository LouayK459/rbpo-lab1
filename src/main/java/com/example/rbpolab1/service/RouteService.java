package com.example.rbpolab1.service;

import com.example.rbpolab1.model.Route;
import com.example.rbpolab1.repository.RouteRepository;
import com.example.rbpolab1.repository.StopRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class RouteService {

    private final RouteRepository routeRepository;
    private final StopRepository stopRepository;
    private final RouteCapacityService capacity;

    public RouteService(RouteRepository routeRepository,
                        StopRepository stopRepository,
                        RouteCapacityService capacity) {
        this.routeRepository = routeRepository;
        this.stopRepository = stopRepository;
        this.capacity = capacity;
    }

    public List<Route> findAll() {
        return routeRepository.findAll();
    }

    public Route findById(Long id) {
        return routeRepository.findById(id)
                .orElseThrow(() ->
                        new NoSuchElementException("Route not found"));
    }

    public Route create(LocalDate date,
                        BigDecimal maxWeight,
                        String status) {
        synchronized (DataWriteLock.LOCK) {
            validateDate(date);
            validateMaxWeight(maxWeight);

            String validStatus = validateStatus(
                    status == null ? "PLANNED" : status
            );

            Route route = new Route(null, date, maxWeight, validStatus);
            return routeRepository.save(route);
        }
    }

    public Route update(Long id, LocalDate date,
                        BigDecimal maxWeight,
                        String status) {
        synchronized (DataWriteLock.LOCK) {
            Route existingRoute = findById(id);

            LocalDate updatedDate = date == null
                    ? existingRoute.getDate() : date;

            BigDecimal updatedMaxWeight = maxWeight == null
                    ? existingRoute.getMaxWeight() : maxWeight;

            String updatedStatus = status == null
                    ? existingRoute.getStatus() : status;

            validateDate(updatedDate);
            validateMaxWeight(updatedMaxWeight);
            updatedStatus = validateStatus(updatedStatus);
            capacity.validateLimit(id, updatedMaxWeight);

            Route updatedRoute = new Route(
                    id,
                    updatedDate,
                    updatedMaxWeight,
                    updatedStatus
            );

            return routeRepository.save(updatedRoute);
        }
    }

    public void delete(Long id) {
        synchronized (DataWriteLock.LOCK) {
            findById(id);

            if (stopRepository.existsByRouteId(id)) {
                throw new IllegalStateException(
                        "Cannot delete a route with stops"
                );
            }

            routeRepository.deleteById(id);
        }
    }

    private void validateDate(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("Date is required");
        }
    }

    private void validateMaxWeight(BigDecimal maxWeight) {
        if (maxWeight == null
                || maxWeight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Max weight must be positive"
            );
        }
    }

    private String validateStatus(String status) {
        Set<String> allowedStatuses = Set.of(
                "PLANNED", "IN_PROGRESS", "COMPLETED"
        );

        if (!allowedStatuses.contains(status)) {
            throw new IllegalArgumentException(
                    "Status must be PLANNED, IN_PROGRESS or COMPLETED"
            );
        }

        return status;
    }
}