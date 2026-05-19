package com.example.tools.mcp.builtin.data;

import static com.example.tools.spi.ToolSchemas.optionalInteger;
import static com.example.tools.spi.ToolSchemas.requiredString;
import static com.example.tools.spi.ToolSchemas.schema;

import com.example.tools.spi.AbstractToolPlugin;
import com.example.tools.spi.ToolContext;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.StringReader;
import java.io.StringWriter;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

/** Pretty-print XML input with configurable indent. */
public final class XmlFormatTool extends AbstractToolPlugin {

    public XmlFormatTool() {
        super(
                "xml_format",
                "Pretty-print an XML document with configurable indent (default 2).",
                schema(requiredString("input"), optionalInteger("indent"))
        );
    }

    @Override
    public String call(JsonNode arguments, ToolContext context) {
        String input = required(arguments, "input").asText();
        int indent = clamp(optionalInt(arguments, "indent", 2), 0, 8);
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            factory.setAttribute("indent-number", indent);
            Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", String.valueOf(indent));
            StringWriter writer = new StringWriter();
            transformer.transform(new StreamSource(new StringReader(input)), new StreamResult(writer));
            return writer.toString();
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to format XML: " + ex.getMessage(), ex);
        }
    }
}
