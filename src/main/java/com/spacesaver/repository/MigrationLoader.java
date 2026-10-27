package com.spacesaver.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MigrationLoader {

    private static final String BASE = "db/migration/";
    private static final Pattern FILE_NAME = Pattern.compile("^V(\\d+)__(.+)\\.sql$");

    private MigrationLoader() {
    }

    public static List<Migration> loadFromClasspath() {
        ClassLoader loader = MigrationLoader.class.getClassLoader();
        List<Migration> migrations = new ArrayList<>();
        for (String raw : readLines(loader, BASE + "index.txt")) {
            String name = raw.strip();
            if (name.isEmpty() || name.startsWith("#")) {
                continue;
            }
            String sql = String.join("\n", readLines(loader, BASE + name));
            migrations.add(parse(name, sql));
        }
        migrations.sort(Comparator.comparingInt(Migration::version));
        return List.copyOf(migrations);
    }

    static Migration parse(String fileName, String sql) {
        Matcher matcher = FILE_NAME.matcher(fileName);
        if (!matcher.matches()) {
            throw new DatabaseException("Invalid migration file name: " + fileName);
        }
        return new Migration(Integer.parseInt(matcher.group(1)), matcher.group(2).replace('_', ' '), sql);
    }

    private static List<String> readLines(ClassLoader loader, String resource) {
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                throw new DatabaseException("Missing classpath resource: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new DatabaseException("Cannot read classpath resource: " + resource, e);
        }
    }
}