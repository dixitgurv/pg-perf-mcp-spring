package io.github.dixitgurv.pgperf.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.github.dixitgurv.pgperf.db.CatalogQueries;
import io.github.dixitgurv.pgperf.db.CatalogQueries.SlowQueryOrder;
import io.github.dixitgurv.pgperf.db.ReadOnlyDatabase;
import tools.jackson.databind.json.JsonMapper;

class PerfToolsTest {

    private final ReadOnlyDatabase db = mock(ReadOnlyDatabase.class);
    private final CatalogQueries catalog = mock(CatalogQueries.class);
    private final PerfTools tools = new PerfTools(db, catalog);

    @Test
    void clampUsesDefaultsAndBounds() {
        assertThat(PerfTools.clamp(null, 10, 50)).isEqualTo(10);
        assertThat(PerfTools.clamp(-1, 10, 50)).isEqualTo(1);
        assertThat(PerfTools.clamp(500, 10, 50)).isEqualTo(50);
        assertThat(PerfTools.clamp(25, 10, 50)).isEqualTo(25);
    }

    @Test
    void orderByMapsChoicesAndRejectsUnknownValues() {
        assertThat(PerfTools.order(null)).isEqualTo(SlowQueryOrder.TOTAL);
        assertThat(PerfTools.order("  ")).isEqualTo(SlowQueryOrder.TOTAL);
        assertThat(PerfTools.order("mean")).isEqualTo(SlowQueryOrder.MEAN);
        assertThatThrownBy(() -> PerfTools.order("fastest"))
                .isInstanceOf(ToolFailure.class)
                .hasMessageContaining("total, mean, calls, io");
    }

    @Test
    void explainUsesDefaultsAndEstimatedPlanNote() {
        JsonMapper json = JsonMapper.builder().build();
        when(db.explain(eq("SELECT 1"), eq(false), eq(15_000)))
                .thenReturn(json.readTree("""
                        [{"Plan":{"Node Type":"Result","Actual Rows":1,"Actual Loops":1,
                         "Actual Total Time":0.1},"Planning Time":0.2}]
                        """));

        ExplainResult result = tools.explainQuery("SELECT 1", false, null);

        assertThat(result.note()).contains("Estimated plan only");
        verify(db).explain("SELECT 1", false, ReadOnlyDatabase.DEFAULT_TIMEOUT_MS);
    }

    @Test
    void catalogMethodsClampedAndTranslated() {
        when(catalog.slowQueries(50, SlowQueryOrder.TOTAL)).thenReturn(List.of(Map.of("query", "SELECT 1")));
        when(catalog.tableHealth(100)).thenReturn(List.of(Map.of("table_name", "public.orders")));
        when(catalog.unusedIndexes(100)).thenReturn(List.of());
        when(catalog.redundantIndexes()).thenReturn(List.of());
        when(catalog.activeQueries(100)).thenReturn(List.of());
        when(catalog.overview()).thenReturn(Map.of("cache_hit_pct", 99));

        assertThat(tools.slowQueries(500, null)).hasSize(1);
        assertThat(tools.tableHealth(500)).hasSize(1);
        assertThat(tools.unusedIndexes(500)).isEmpty();
        assertThat(tools.redundantIndexes()).isEmpty();
        assertThat(tools.activeQueries(500)).isEmpty();
        assertThat(tools.databaseOverview()).containsKey("cache_hit_pct");
    }
}
