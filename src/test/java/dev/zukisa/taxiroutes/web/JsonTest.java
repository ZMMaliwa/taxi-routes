package dev.zukisa.taxiroutes.web;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonTest {

    @Test
    void writesNestedValues() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", "Cape Town");
        m.put("stops", List.of(1, 2.5, true));
        m.put("missing", null);
        m.put("whole", 3.0);
        assertEquals("{\"name\":\"Cape Town\",\"stops\":[1,2.5,true],\"missing\":null,\"whole\":3}", Json.write(m));
    }

    @Test
    void escapesSpecialCharacters() {
        assertEquals("\"a\\\"b\\\\c\\nd\\u003c/script>\"", Json.write("a\"b\\c\nd</script>"));
        assertEquals("\"\\u0001\"", Json.write("\u0001"));
    }

    @Test
    void keepsUnicodeText() {
        assertEquals("\"CBD – Bellville\"", Json.write("CBD – Bellville"));
    }
}
