package org.example.dbex;

import org.example.dbex.config.ApiResponse;
import org.example.dbex.controller.SqlController;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlPracticeMetadataTests {

    @Test
    void exposesThirtyPracticesWithCorrectRealStudentId() {
        ApiResponse response = new SqlController(null).practices();

        assertEquals(0, response.getCode());
        List<?> practices = (List<?>) response.getData();
        assertEquals(30, practices.size());

        Map<?, ?> practice28 = (Map<?, ?>) practices.get(27);
        String title = String.valueOf(practice28.get("title"));
        String sql = String.valueOf(practice28.get("sql"));
        assertTrue(title.contains("2026001"));
        assertFalse(title.contains("20260003"));
        assertTrue(sql.contains("Sno = '2026001'"));
    }
}
