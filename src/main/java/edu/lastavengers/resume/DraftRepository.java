package edu.lastavengers.resume;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import edu.lastavengers.resume.ResumeController.Layout;

@Repository
@Profile("postgres")
class DraftRepository {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    DraftRepository(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    record Summary(long id, String title, Layout layout, Instant updatedAt) {}
    record SavedDraft(String title, Layout layout, ResumeDraft content) {}

    // The list only needs titles and templates. Load personal details when a draft is opened.
    List<Summary> list(long ownerId) {
        return jdbc.query("""
                SELECT id, title, layout, updated_at FROM resume_drafts
                WHERE owner_id = ? ORDER BY updated_at DESC, id DESC
                """, (row, index) -> new Summary(row.getLong("id"), row.getString("title"),
                    Layout.valueOf(row.getString("layout")), row.getTimestamp("updated_at").toInstant()), ownerId);
    }

    Optional<SavedDraft> find(long ownerId, long id) {
        return jdbc.query("""
                SELECT title, layout, content FROM resume_drafts WHERE owner_id = ? AND id = ?
                """, (row, index) -> new SavedDraft(row.getString("title"), Layout.valueOf(row.getString("layout")),
                    json.readValue(row.getString("content"), ResumeDraft.class)), ownerId, id)
            .stream().findFirst();
    }

    long create(long ownerId, String title, Layout layout, ResumeDraft draft) {
        return jdbc.queryForObject("""
                INSERT INTO resume_drafts (owner_id, title, layout, content)
                VALUES (?, ?, ?, CAST(? AS jsonb)) RETURNING id
                """, Long.class, ownerId, title, layout.name(), json.writeValueAsString(draft));
    }

    boolean update(long ownerId, long id, String title, Layout layout, ResumeDraft draft) {
        return jdbc.update("""
                UPDATE resume_drafts SET title = ?, layout = ?, content = CAST(? AS jsonb),
                    updated_at = CURRENT_TIMESTAMP
                WHERE owner_id = ? AND id = ?
                """, title, layout.name(), json.writeValueAsString(draft), ownerId, id) == 1;
    }

    boolean delete(long ownerId, long id) {
        return jdbc.update("DELETE FROM resume_drafts WHERE owner_id = ? AND id = ?", ownerId, id) == 1;
    }

    // Copy the owner's draft in one statement. Scores and gallery consent stay separate.
    Optional<Long> copy(long ownerId, long id) {
        return jdbc.queryForList("""
                INSERT INTO resume_drafts (owner_id, title, layout, content)
                SELECT owner_id, left('Copy of ' || title, 100), layout, content
                FROM resume_drafts WHERE owner_id = ? AND id = ?
                RETURNING id
                """, Long.class, ownerId, id).stream().findFirst();
    }
}
