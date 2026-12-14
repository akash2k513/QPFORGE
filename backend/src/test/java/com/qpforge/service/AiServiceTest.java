package com.qpforge.service;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AiServiceTest {

    private static int sum(Map<String, Integer> m) { return m.values().stream().mapToInt(Integer::intValue).sum(); }

    @Test
    void splitsEvenly() {
        Map<String, Integer> w = new LinkedHashMap<>();
        w.put("Unit 1", 50);
        w.put("Unit 2", 50);
        assertEquals(Map.of("Unit 1", 5, "Unit 2", 5), AiService.allocate(10, w));
    }

    @Test
    void alwaysAddsUpToTheCount() {
        Map<String, Integer> w = new LinkedHashMap<>();
        w.put("A", 30);
        w.put("B", 30);
        w.put("C", 40);
        Map<String, Integer> out = AiService.allocate(7, w);
        assertEquals(7, sum(out));
        assertEquals(3, out.get("C"));
    }

    @Test
    void unitsWithZeroWeightGetNothing() {
        Map<String, Integer> w = new LinkedHashMap<>();
        w.put("A", 100);
        w.put("B", 0);
        assertEquals(Map.of("A", 4), AiService.allocate(4, w));
    }

    @Test
    void noWeightageMeansOneUnnamedGroup() {
        assertEquals(Map.of("", 6), AiService.allocate(6, Map.of()));
        assertEquals(Map.of("", 6), AiService.allocate(6, null));
    }
}
