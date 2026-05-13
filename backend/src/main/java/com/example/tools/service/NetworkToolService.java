package com.example.tools.service;

import com.example.tools.model.NetworkResolveRequest;
import com.example.tools.model.NetworkResolveResponse;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.List;

public class NetworkToolService {

    public NetworkResolveResponse resolve(NetworkResolveRequest request) {
        if (request.host() == null || request.host().isBlank()) {
            throw new IllegalArgumentException("域名或 IP 不能为空");
        }
        String host = request.host().trim();
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            List<String> values = Arrays.stream(addresses)
                    .map(InetAddress::getHostAddress)
                    .distinct()
                    .toList();
            String canonicalHostName = addresses.length > 0 ? addresses[0].getCanonicalHostName() : "";
            return new NetworkResolveResponse(host, values, canonicalHostName);
        } catch (Exception ex) {
            throw new IllegalArgumentException("域名或 IP 解析失败: " + ex.getMessage(), ex);
        }
    }
}
