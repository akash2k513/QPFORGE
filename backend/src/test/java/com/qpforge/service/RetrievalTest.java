package com.qpforge.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RetrievalTest {

    @Test
    void chunksRememberTheirPageNumbers() {
        String text = "[page 1]\nIntro text about cells.\n[page 2]\n" + "Photosynthesis happens in chloroplasts. ".repeat(60);
        List<Retrieval.Chunk> chunks = Retrieval.chunk("bio.pdf", text);
        assertFalse(chunks.isEmpty());
        assertEquals("1", chunks.get(0).page());
        assertEquals("2", chunks.get(chunks.size() - 1).page());
    }

    @Test
    void picksPassagesThatMatchTheQuery() {
        List<Retrieval.Chunk> chunks = new ArrayList<>(Retrieval.chunk("a.txt", "Mitochondria produce energy for the cell. ".repeat(80)));
        chunks.addAll(Retrieval.chunk("b.txt", "The French Revolution began in 1789 in Paris. ".repeat(80)));
        String ctx = new Retrieval.Index(chunks).context("French Revolution Paris", 2000);
        assertTrue(ctx.contains("French Revolution"));
        assertFalse(ctx.contains("Mitochondria"));
    }

    @Test
    void aSecondBookIsUsedEvenWhenTheFirstIsHuge() {
        List<Retrieval.Chunk> chunks = new ArrayList<>(Retrieval.chunk("book1.pdf", "Algebra and equations. ".repeat(4000)));
        chunks.addAll(Retrieval.chunk("book2.pdf", "Thermodynamics entropy heat engines. ".repeat(100)));
        String ctx = new Retrieval.Index(chunks).context("entropy thermodynamics", 5000);
        assertTrue(ctx.contains("[book2.pdf"));
    }

    @Test
    void includesEverythingWhenItAllFits() {
        List<Retrieval.Chunk> chunks = new ArrayList<>(Retrieval.chunk("a.txt", "First short note about rivers."));
        chunks.addAll(Retrieval.chunk("b.txt", "Second short note about mountains."));
        String ctx = new Retrieval.Index(chunks).context("anything", 50_000);
        assertTrue(ctx.contains("[a.txt"));
        assertTrue(ctx.contains("[b.txt"));
    }

    @Test
    void staysWithinTheBudget() {
        List<Retrieval.Chunk> chunks = Retrieval.chunk("big.txt", "River delta sediment flood plain. ".repeat(3000));
        String ctx = new Retrieval.Index(chunks).context("river delta", 6000);
        assertTrue(ctx.length() <= 6000, "context was " + ctx.length());
    }

    @Test
    void labelsPassagesWithFileAndPage() {
        List<Retrieval.Chunk> chunks = Retrieval.chunk("notes.pdf", "[page 7]\nOsmosis moves water across membranes.");
        String ctx = new Retrieval.Index(chunks).context("osmosis", 5000);
        assertTrue(ctx.contains("[notes.pdf, p.7]"));
    }

    @Test
    void emptyIndexGivesEmptyContext() {
        assertEquals("", new Retrieval.Index(List.of()).context("anything", 1000));
    }
}
