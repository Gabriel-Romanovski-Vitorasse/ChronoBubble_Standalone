package com.gabriel.chronobubble;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** O jogo ignora em silêncio os nomes antigos das mesas de saque: a quantidade e a chance deixam de valer. */
class LootTableFormatTest {
    @Test
    void lootTablesUseTheNamesThisVersionReads() throws Exception {
        try (var files = Files.walk(Path.of("src/main/resources/data/chrono_bubble/loot_table"))) {
            List<String> old = files.filter(p -> p.toString().endsWith(".json")).filter(p -> {
                try {
                    return Files.readString(p).matches("(?s).*\"(functions|function|conditions)\"\\s*:.*");
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).map(p -> p.getFileName().toString()).sorted().toList();
            assertEquals(List.of(), old);
        }
    }
}
