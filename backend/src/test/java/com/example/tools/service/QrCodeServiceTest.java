package com.example.tools.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.model.QrCodeRequest;
import org.junit.jupiter.api.Test;

class QrCodeServiceTest {

    private final QrCodeService service = new QrCodeService();

    @Test
    void generatesQrAssets() {
        var response = service.generate(new QrCodeRequest("https://example.com", 256, 2, "#111827", "#ffffff"));
        assertTrue(response.pngDataUrl().startsWith("data:image/png;base64,"));
        assertTrue(response.svg().contains("<svg"));
    }
}
