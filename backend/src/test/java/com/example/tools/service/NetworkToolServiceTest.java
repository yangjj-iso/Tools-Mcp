package com.example.tools.service;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.example.tools.model.NetworkResolveRequest;
import org.junit.jupiter.api.Test;

class NetworkToolServiceTest {

    private final NetworkToolService service = new NetworkToolService();

    @Test
    void resolvesLocalhost() {
        var response = service.resolve(new NetworkResolveRequest("localhost"));
        assertFalse(response.addresses().isEmpty());
    }
}
