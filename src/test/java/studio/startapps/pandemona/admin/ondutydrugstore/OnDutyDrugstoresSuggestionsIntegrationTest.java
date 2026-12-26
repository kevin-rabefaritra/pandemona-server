package studio.startapps.pandemona.admin.ondutydrugstore;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;
import studio.startapps.pandemona.admin.drugstore.DrugstorePreview;
import studio.startapps.pandemona.admin.ondutydrugstore.internal.OnDutyDrugstoresService;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OnDutyDrugstoresSuggestionsIntegrationTest {

    @Autowired
    OnDutyDrugstoresService onDutyDrugstoresService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        cleanUp();
        today = LocalDate.now();

        for (long id = 1; id <= 14; id++) {
            insertDrugstore(id, "Pharmacie " + (char) ('A' + id - 1));
        }

        // Team A: the usual set, twice in the recent past
        insertPeriod(1, today.minusDays(21), today.minusDays(14), false, 1, 2, 3, 4, 5, 6, 9, 10, 11, 12, 13, 14);
        insertPeriod(2, today.minusDays(14), today.minusDays(7), false, 1, 2, 3, 4, 5, 6);

        // Team B (7, 8): only in periods that must be ignored
        insertPeriod(3, today.minusDays(200), today.minusDays(193), false, 1, 7, 8); // older than 120 days
        insertPeriod(4, today.plusDays(7), today.plusDays(14), false, 1, 7, 8);       // not started yet
        insertPeriod(5, today.minusDays(10), today.minusDays(3), true, 1, 7, 8);      // soft-deleted

        // Team B ongoing period: started, still valid
        insertPeriod(6, today.minusDays(5), today.plusDays(2), false, 7, 8);
    }

    @AfterEach
    void destroy() {
        cleanUp();
    }

    @Test
    void blankKeywordShouldSuggestFrequentCompanionsExcludingPickedOnes() {
        List<DrugstorePreview> suggestions = onDutyDrugstoresService.getSuggestions("", List.of(1L));

        // 2..6 appear in both recent periods (score 2), 9..13 in one (score 1), 14 is cut by the top-10 limit
        assertEquals(List.of(2L, 3L, 4L, 5L, 6L, 9L, 10L, 11L, 12L, 13L), ids(suggestions));
    }

    @Test
    void blankKeywordShouldRequireAllPickedDrugstores() {
        List<DrugstorePreview> suggestions = onDutyDrugstoresService.getSuggestions("", List.of(1L, 2L));

        assertEquals(List.of(3L, 4L, 5L, 6L, 9L, 10L, 11L, 12L, 13L, 14L), ids(suggestions));
    }

    @Test
    void blankKeywordShouldIgnoreOldFutureAndDeletedPeriods() {
        // 7 only ever appeared with 1 in old, future or soft-deleted periods
        assertEquals(List.of(), ids(onDutyDrugstoresService.getSuggestions("", List.of(1L, 7L))));

        // ... but its ongoing period still counts
        assertEquals(List.of(8L), ids(onDutyDrugstoresService.getSuggestions("", List.of(7L))));
    }

    @Test
    void blankKeywordWithoutIdsShouldReturnNothing() {
        assertEquals(List.of(), onDutyDrugstoresService.getSuggestions("", List.of()));
        assertEquals(List.of(), onDutyDrugstoresService.getSuggestions("", null));
        assertEquals(List.of(), onDutyDrugstoresService.getSuggestions(null, null));
    }

    @Test
    void whitespaceKeywordShouldBeTreatedAsBlank() {
        List<DrugstorePreview> suggestions = onDutyDrugstoresService.getSuggestions("   ", List.of(1L));

        assertEquals(List.of(2L, 3L, 4L, 5L, 6L, 9L, 10L, 11L, 12L, 13L), ids(suggestions));
    }

    @Test
    void nonBlankKeywordShouldOnlySearchByKeywordAndIgnoreIds() {
        // Exact name match on drugstore 7, which co-occurrence would never suggest together with 1
        List<DrugstorePreview> suggestions = onDutyDrugstoresService.getSuggestions("Pharmacie G", List.of(1L));

        assertEquals(1, suggestions.size());
        assertEquals(7L, suggestions.getFirst().id());
        assertEquals("Pharmacie G", suggestions.getFirst().name());
    }

    private static List<Long> ids(List<DrugstorePreview> previews) {
        return previews.stream().map(DrugstorePreview::id).toList();
    }

    private void insertDrugstore(long id, String name) {
        jdbcTemplate.update(
            "INSERT INTO drugstore (id, name, address, city, deleted) VALUES (?, ?, ?, ?, ?)",
            id, name, "some address", "ANTANANARIVO", false);
    }

    private void insertPeriod(long id, LocalDate start, LocalDate end, boolean deleted, long... drugstoreIds) {
        jdbcTemplate.update(
            "INSERT INTO onduty_drugstores (id, start_date, end_date, deleted) VALUES (?, ?, ?, ?)",
            id, Date.valueOf(start), Date.valueOf(end), deleted);
        for (long drugstoreId : drugstoreIds) {
            jdbcTemplate.update(
                "INSERT INTO onduty_drugstores_drugstore (onduty_drugstores_id, drugstore_id) VALUES (?, ?)",
                id, drugstoreId);
        }
    }

    private void cleanUp() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "onduty_drugstores_drugstore", "onduty_drugstores", "drugstore");
    }
}
