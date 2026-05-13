package com.example.tools.model;

import java.util.List;

public record NetworkResolveResponse(String host, List<String> addresses, String canonicalHostName) {
}
