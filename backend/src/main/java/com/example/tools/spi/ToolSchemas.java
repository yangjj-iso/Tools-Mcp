package com.example.tools.spi;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

public final class ToolSchemas {

    private ToolSchemas() {
    }

    public static ObjectNode schema(ObjectNode... properties) {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "object");
        ObjectNode props = JsonNodeFactory.instance.objectNode();
        ArrayNode required = JsonNodeFactory.instance.arrayNode();
        for (ObjectNode property : properties) {
            ObjectNode copy = property.deepCopy();
            String name = copy.remove("_name").asText();
            boolean isRequired = copy.remove("_required").asBoolean(false);
            props.set(name, copy);
            if (isRequired) {
                required.add(name);
            }
        }
        schema.set("properties", props);
        if (!required.isEmpty()) {
            schema.set("required", required);
        }
        schema.put("additionalProperties", false);
        return schema;
    }

    public static ObjectNode requiredString(String name) {
        ObjectNode node = optionalString(name);
        node.put("_required", true);
        return node;
    }

    public static ObjectNode optionalString(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", false);
        node.put("type", "string");
        return node;
    }

    public static ObjectNode requiredArray(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", true);
        node.put("type", "array");
        ObjectNode items = JsonNodeFactory.instance.objectNode();
        items.put("type", "string");
        node.set("items", items);
        return node;
    }

    public static ObjectNode optionalInteger(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", false);
        node.put("type", "integer");
        return node;
    }

    public static ObjectNode optionalBoolean(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", false);
        node.put("type", "boolean");
        return node;
    }

    public static ObjectNode requiredInteger(String name) {
        ObjectNode node = optionalInteger(name);
        node.put("_required", true);
        return node;
    }

    public static ObjectNode optionalArray(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", false);
        node.put("type", "array");
        ObjectNode items = JsonNodeFactory.instance.objectNode();
        items.put("type", "string");
        node.set("items", items);
        return node;
    }

    public static ObjectNode optionalObject(String name) {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("_name", name);
        node.put("_required", false);
        node.put("type", "object");
        return node;
    }
}
