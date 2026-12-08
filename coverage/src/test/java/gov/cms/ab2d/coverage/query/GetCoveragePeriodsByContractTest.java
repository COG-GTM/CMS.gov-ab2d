package gov.cms.ab2d.coverage.query;

import gov.cms.ab2d.coverage.CoverageV3PostgresContainer;
import gov.cms.ab2d.coverage.model.YearMonthRecord;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

@Testcontainers
class GetCoveragePeriodsByContractTest {

    @Container
    private static final CoverageV3PostgresContainer container = new CoverageV3PostgresContainer();

    GetCoveragePeriodsByContract query;

    @BeforeEach
    void setup() {
        query = new GetCoveragePeriodsByContract(container.getDataSource());
    }

    @Test
    void test_expected_periods_for_Z0000()  {
        val periods = query.getCoveragePeriodsForContract("Z0000");
        assertEquals(9, periods.size());
        assertEquals("YearMonthRecord(year=2025, month=6)", periods.get(0).toString());
        assertEquals("YearMonthRecord(year=2025, month=7)", periods.get(1).toString());
        assertEquals("YearMonthRecord(year=2025, month=8)", periods.get(2).toString());
        assertEquals("YearMonthRecord(year=2025, month=9)", periods.get(3).toString());
        assertEquals("YearMonthRecord(year=2025, month=10)", periods.get(4).toString());
        assertEquals("YearMonthRecord(year=2025, month=11)", periods.get(5).toString());
        assertEquals("YearMonthRecord(year=2025, month=12)", periods.get(6).toString());
        assertEquals("YearMonthRecord(year=2026, month=1)", periods.get(7).toString());
        assertEquals("YearMonthRecord(year=2026, month=2)", periods.get(8).toString());
    }

    @Test
    void test_expected_periods_for_Z7777()  {
        val periods = query.getCoveragePeriodsForContract("Z7777");
        assertEquals(3, periods.size());
        assertEquals("YearMonthRecord(year=2025, month=12)", periods.get(0).toString());
        assertEquals("YearMonthRecord(year=2026, month=1)", periods.get(1).toString());
        assertEquals("YearMonthRecord(year=2026, month=2)", periods.get(2).toString());
    }

    @Test
    void test_expected_periods_for_Z8888()  {
        val periods = query.getCoveragePeriodsForContract("Z8888");
        assertEquals(3, periods.size());
        assertEquals("YearMonthRecord(year=2025, month=7)", periods.get(0).toString());
        assertEquals("YearMonthRecord(year=2025, month=8)", periods.get(1).toString());
        assertEquals("YearMonthRecord(year=2025, month=9)", periods.get(2).toString());
    }

    @Test
    void test_expected_periods_for_Z9999()  {
        val periods = query.getCoveragePeriodsForContract("Z9999");
        assertEquals(6, periods.size());
        assertEquals("YearMonthRecord(year=2025, month=9)", periods.get(0).toString());
        assertEquals("YearMonthRecord(year=2025, month=10)", periods.get(1).toString());
        assertEquals("YearMonthRecord(year=2025, month=11)", periods.get(2).toString());
        assertEquals("YearMonthRecord(year=2025, month=12)", periods.get(3).toString());
        assertEquals("YearMonthRecord(year=2026, month=1)", periods.get(4).toString());
        assertEquals("YearMonthRecord(year=2026, month=2)", periods.get(5).toString());
    }

    @Test
    void test_query_for_nonexistent_contract() {
        val periods = query.getCoveragePeriodsForContract("ABC");
        assertTrue(periods.isEmpty());
    }

    private static final String DISTINCT_PERIODS_QUERY = """
        select distinct year, month from v3.coverage_v3 where contract = :contract
        union
        select distinct year, month from v3.coverage_v3_historical where contract = :contract
        order by year asc, month asc
        """;

    @ParameterizedTest
    @ValueSource(strings = {"Z0000", "Z7777", "Z8888", "Z9999", "ABC"})
    void test_periods_match_distinct_query(String contract) {
        val expected = new NamedParameterJdbcTemplate(container.getDataSource()).query(
                DISTINCT_PERIODS_QUERY,
                new MapSqlParameterSource().addValue("contract", contract),
                (rs, rowNum) -> new YearMonthRecord(rs.getInt(1), rs.getInt(2)));
        List<YearMonthRecord> actual = query.getCoveragePeriodsForContract(contract);
        assertEquals(expected, actual);
    }

    @Test
    void test_periods_with_gaps_and_overlap_across_tables() {
        val template = new NamedParameterJdbcTemplate(container.getDataSource());
        val noParams = new MapSqlParameterSource();
        template.update("""
            insert into v3.coverage_v3_historical values
                (1, 'Z5555', 2025, 1, 'M1'), (2, 'Z5555', 2025, 1, 'M2'), (1, 'Z5555', 2025, 2, 'M1'),
                (1, 'Z5555', 2025, 4, 'M1'), (1, 'Z5555', 2025, 12, 'M1')
            on conflict do nothing
            """, noParams);
        template.update("""
            insert into v3.coverage_v3 values
                (1, 'Z5555', 2025, 4, 'M1'), (2, 'Z5555', 2025, 12, 'M2'), (1, 'Z5555', 2026, 2, 'M1')
            on conflict do nothing
            """, noParams);

        val expected = template.query(
                DISTINCT_PERIODS_QUERY,
                new MapSqlParameterSource().addValue("contract", "Z5555"),
                (rs, rowNum) -> new YearMonthRecord(rs.getInt(1), rs.getInt(2)));
        val periods = query.getCoveragePeriodsForContract("Z5555");
        assertEquals(expected, periods);
        assertEquals(List.of(
                new YearMonthRecord(2025, 1),
                new YearMonthRecord(2025, 2),
                new YearMonthRecord(2025, 4),
                new YearMonthRecord(2025, 12),
                new YearMonthRecord(2026, 2)), periods);
    }

}
