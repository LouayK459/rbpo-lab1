package com.example.rbpolab1;

import com.example.rbpolab1.service.RouteService;
import com.example.rbpolab1.service.ShipmentAssignmentService;
import com.example.rbpolab1.service.ShipmentService;
import com.example.rbpolab1.service.StopService;
import com.example.rbpolab1.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class Lab2RelationshipsTests {
    @Autowired private UserService users;
    @Autowired private ShipmentService shipments;
    @Autowired private RouteService routes;
    @Autowired private StopService stops;
    @Autowired private ShipmentAssignmentService assignments;

    @Test
    void independentDeliveryWorkflowsPreserveRelationships() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> verifyDelivery("First sender"));
            var second = executor.submit(() -> verifyDelivery("Second sender"));
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        }
    }

    private void verifyDelivery(String name) {
        var user = users.create(name);
        var route = routes.create(LocalDate.now().plusDays(1), BigDecimal.TEN, null);
        var shipment = shipments.create(user.getId(), "Test address", BigDecimal.ONE, null);
        var stop = stops.create(route.getId(), "Test address", 1);
        var assignment = assignments.create(shipment.getId(), stop.getId(), null);

        assertEquals(user.getId(), shipments.findById(shipment.getId()).getSenderId());
        assertEquals(route.getId(), stops.findById(stop.getId()).getRouteId());
        assertEquals(shipment.getId(), assignments.findById(assignment.getId()).getShipmentId());
        assertEquals(stop.getId(), assignments.findById(assignment.getId()).getStopId());

        assertThrows(IllegalStateException.class, () -> users.delete(user.getId()));
        assertThrows(IllegalStateException.class, () -> routes.delete(route.getId()));
        assertThrows(IllegalStateException.class, () -> shipments.delete(shipment.getId()));
        assertThrows(IllegalStateException.class, () -> stops.delete(stop.getId()));

        assignments.delete(assignment.getId());
        stops.delete(stop.getId());
        shipments.delete(shipment.getId());
        routes.delete(route.getId());
        users.delete(user.getId());
    }
}
