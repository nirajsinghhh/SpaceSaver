package com.spacesaver.repository;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public record Migration(int version, String description, String sql) {

    public Migration {
        if (version <= 0) {
            throw new IllegalArgumentException("Migration version must be positive: " + version);
        }
        if (sql == null) {
            throw new IllegalArgumentException("Migration sql must not be null");
        }
    }

    public List<String> statements() {
        String cleaned = sql.lines()
                .filter(line -> !line.stripLeading().startsWith("--"))
                .collect(Collectors.joining("\n"));
        return Arrays.stream(cleaned.split(";"))
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}