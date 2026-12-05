package com.example.rbpolab1;

import com.example.rbpolab1.repository.*;
import com.example.rbpolab1.service.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class RouteCapacityTests {
    @Test
    void capacityIsPreservedAcrossAllWrites() {
        var userRepo = new UserRepository();
        var routeRepo = new RouteRepository();
        var stopRepo = new StopRepository();
        var shipmentRepo = new ShipmentRepository();
        var assignmentRepo = new ShipmentAssignmentRepository();
        var capacity = new RouteCapacityService(routeRepo, stopRepo, shipmentRepo, assignmentRepo);
        var users = new UserService(userRepo, shipmentRepo);
        var routes = new RouteService(routeRepo, stopRepo, capacity);
        var stops = new StopService(stopRepo, routeRepo, assignmentRepo, capacity);
        var shipments = new ShipmentService(shipmentRepo, userRepo, assignmentRepo, capacity);
        var assignments = new ShipmentAssignmentService(assignmentRepo, shipmentRepo, stopRepo, capacity);

        var user = users.create("Sender");
        var route = routes.create(LocalDate.now(), new BigDecimal("100"), null);
        var other = routes.create(LocalDate.now(), new BigDecimal("50"), null);
        var stop = stops.create(route.getId(), "A", 1);
        var secondStop = stops.create(route.getId(), "B", 2);
        var otherStop = stops.create(other.getId(), "C", 3);
        var first = shipments.create(user.getId(), "A", new BigDecimal("8"), null);
        var heavy = shipments.create(user.getId(), "B", new BigDecimal("95"), null);
        var exact = shipments.create(user.getId(), "B", new BigDecimal("92"), null);
        var a = assignments.create(first.getId(), stop.getId(), null);
        assertThrows(IllegalStateException.class, () -> assignments.create(heavy.getId(), secondStop.getId(), null));
        assertEquals(1, assignments.findAll().size());
        var b = assignments.create(exact.getId(), secondStop.getId(), null);
        // Equality is allowed; unchanged assignments are not counted twice.
        assignments.update(b.getId(), null, null, "IN_PROGRESS");
        assertThrows(IllegalStateException.class, () -> assignments.update(b.getId(), heavy.getId(), null, null));
        assertEquals(exact.getId(), assignments.findById(b.getId()).getShipmentId());
        assertThrows(IllegalStateException.class, () -> assignments.update(b.getId(), null, otherStop.getId(), null));
        assertEquals(secondStop.getId(), assignments.findById(b.getId()).getStopId());
        assertThrows(IllegalStateException.class, () -> shipments.update(first.getId(), null, null, new BigDecimal("9"), null));
        assertEquals(new BigDecimal("8"), shipments.findById(first.getId()).getWeight());
        assertThrows(IllegalStateException.class, () -> routes.update(route.getId(), null, new BigDecimal("99"), null));
        assertEquals(new BigDecimal("100"), routes.findById(route.getId()).getMaxWeight());
        assertThrows(IllegalStateException.class, () -> stops.update(secondStop.getId(), other.getId(), null, null));
        assertEquals(route.getId(), stops.findById(secondStop.getId()).getRouteId());
        stops.update(stop.getId(), null, "New address", null);
        assignments.delete(b.getId());
        assignments.delete(a.getId());
        assignments.create(heavy.getId(), secondStop.getId(), null);
    }
}
