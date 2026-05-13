package com.example.tools.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.tools.model.ExtractedValue;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonToolServiceTest {

    private final JsonToolService service = new JsonToolService(new ObjectMapper());

    @Test
    void formatsAndExtractsJson() {
        String source = """
                {
                  "user": {
                    "name": "Ada",
                    "profile": {
                      "email": "ada@example.com"
                    }
                  },
                  "items": [
                    {
                      "id": 7,
                      "title": "Notebook"
                    }
                  ]
                }
                """;

        String pretty = service.formatJson(source, true);
        assertTrue(pretty.contains("\n"));

        List<ExtractedValue> values = service.extractJson(source, List.of("user.name", "items[0].title", "items[1].title"));
        assertEquals("Ada", values.get(0).formatted());
        assertEquals("Notebook", values.get(1).formatted());
        assertFalse(values.get(2).found());
    }
}
