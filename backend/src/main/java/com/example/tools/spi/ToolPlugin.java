package com.example.tools.spi;

import com.fasterxml.jackson.databind.JsonNode;

public interface ToolPlugin {

    ToolSpec spec();

    String call(JsonNode arguments, ToolContext context) throws Exception;
}
