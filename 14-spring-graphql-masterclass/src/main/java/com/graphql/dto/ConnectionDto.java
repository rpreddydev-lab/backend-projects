package com.graphql.dto;

import com.graphql.entity.Book;

import java.util.Base64;
import java.util.List;

/**
 * Cursor-based pagination Connection/Edge/PageInfo types.
 * Mirrors the BookConnection / BookEdge / PageInfo types in schema.graphqls.
 *
 * Cursor encoding: Base64("book:<id>") — opaque to the client.
 */
public class ConnectionDto {

    public record PageInfo(
            boolean hasNextPage,
            boolean hasPreviousPage,
            String startCursor,
            String endCursor
    ) {}

    public record BookEdge(Book node, String cursor) {}

    public record BookConnection(
            List<BookEdge> edges,
            PageInfo pageInfo,
            int totalCount
    ) {}

    // ── Cursor helpers ────────────────────────────────────────────────────────

    public static String encodeCursor(Long id) {
        return Base64.getEncoder().encodeToString(("book:" + id).getBytes());
    }

    public static Long decodeCursor(String cursor) {
        String decoded = new String(Base64.getDecoder().decode(cursor));
        return Long.parseLong(decoded.replace("book:", ""));
    }
}
