package com.example.rbpolab1.service;

import com.example.rbpolab1.model.ShipmentAssignment;
import com.example.rbpolab1.repository.RouteRepository;
import com.example.rbpolab1.repository.ShipmentAssignmentRepository;
import com.example.rbpolab1.repository.ShipmentRepository;
import com.example.rbpolab1.repository.StopRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class RouteCapacityService {
    private final RouteRepository routes;
    private final StopRepository stops;
    private final ShipmentRepository shipments;
    private final ShipmentAssignmentRepository assignments;

    public RouteCapacityService(RouteRepository routes, StopRepository stops,
                                ShipmentRepository shipments,
                                ShipmentAssignmentRepository assignments) {
        this.routes = routes;
        this.stops = stops;
        this.shipments = shipments;
        this.assignments = assignments;
    }

    // Called by the write services while holding DataWriteLock.LOCK.
    void validateAssignment(Long shipmentId, Long stopId, Long excludedId) {
        Long routeId = routeOf(stopId);
        BigDecimal total = totalWeight(routeId, excludedId, null)
                .add(weightOf(shipmentId));
        validateLimit(routeId, total, limitOf(routeId));
    }

    void validateShipmentWeight(Long shipmentId, BigDecimal newWeight) {
        for (ShipmentAssignment assignment : assignments.findAll()) {
            if (shipmentId.equals(assignment.getShipmentId())) {
                Long routeId = routeOf(assignment.getStopId());
                BigDecimal total = totalWeight(routeId, assignment.getId(), null)
                        .add(newWeight);
                validateLimit(routeId, total, limitOf(routeId));
            }
        }
    }

    void validateStopMove(Long stopId, Long routeId) {
        BigDecimal total = totalWeight(routeId, null, stopId);
        for (ShipmentAssignment assignment : assignments.findAll()) {
            if (stopId.equals(assignment.getStopId())) {
                total = total.add(weightOf(assignment.getShipmentId()));
            }
        }
        validateLimit(routeId, total, limitOf(routeId));
    }

    void validateLimit(Long routeId, BigDecimal newLimit) {
        validateLimit(routeId, totalWeight(routeId, null, null), newLimit);
    }

    private BigDecimal totalWeight(Long routeId, Long excludedAssignmentId,
                                   Long excludedStopId) {
        BigDecimal total = BigDecimal.ZERO;
        for (ShipmentAssignment assignment : assignments.findAll()) {
            if (assignment.getId().equals(excludedAssignmentId)
                    || assignment.getStopId().equals(excludedStopId)) {
                continue;
            }
            if (routeId.equals(routeOf(assignment.getStopId()))) {
                total = total.add(weightOf(assignment.getShipmentId()));
            }
        }
        return total;
    }

    private Long routeOf(Long stopId) {
        return stops.findById(stopId).orElseThrow().getRouteId();
    }

    private BigDecimal weightOf(Long shipmentId) {
        return shipments.findById(shipmentId).orElseThrow().getWeight();
    }

    private BigDecimal limitOf(Long routeId) {
        return routes.findById(routeId).orElseThrow().getMaxWeight();
    }

    private void validateLimit(Long routeId, BigDecimal total, BigDecimal limit) {
        if (total.compareTo(limit) > 0) {
            throw new IllegalStateException("Route " + routeId
                    + " weight limit exceeded");
        }
    }
}
