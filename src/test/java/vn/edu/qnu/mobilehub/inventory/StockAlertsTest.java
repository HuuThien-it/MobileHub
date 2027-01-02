package vn.edu.qnu.mobilehub.inventory;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.edu.qnu.mobilehub.catalog.ProductService.Row;

import static org.junit.jupiter.api.Assertions.*;

class StockAlertsTest {
    private static Row row(String id, boolean active, Long stock) {
        return new Row(id,id,"Fixture", "Fixture",12,100000,active,stock);
    }

    private static final List<Row> ROWS=List.of(
            row("zero",true,0L), row("one",true,1L), row("five",true,5L),
            row("six",true,6L), row("large",true,Long.MAX_VALUE),
            row("inactive-zero",false,0L), row("inactive-low",false,2L),
            row("missing",true,null), row("negative",true,-1L));

    @Test void classifiesBoundaryAndExcludesInactiveAndCorruptStock() {
        var result=StockAlerts.evaluate(ROWS,"all");
        assertEquals(5L,result.threshold());
        assertEquals(Set.of("one","five"),result.lowIds());
        assertEquals(Set.of("zero"),result.outIds());
        assertEquals(3,result.attentionCount());
        assertEquals(ROWS,result.rows());
    }

    @Test void filtersDoNotChangeGlobalCountsOrInputOrder() {
        var expected=StockAlerts.evaluate(ROWS,"all");
        for (var raw: List.of("attention","low","out")) {
            var result=StockAlerts.evaluate(ROWS,raw);
            assertEquals(expected.lowIds(),result.lowIds());
            assertEquals(expected.outIds(),result.outIds());
            assertEquals(3,result.attentionCount());
        }
        assertEquals(List.of("zero","one","five"),ids("attention"));
        assertEquals(List.of("one","five"),ids("low"));
        assertEquals(List.of("zero"),ids("out"));
        assertEquals(ROWS,StockAlerts.evaluate(ROWS,"all").rows());
    }

    @Test void emptyAndUnknownFilterAreSafe() {
        var empty=StockAlerts.evaluate(List.of(),"attention");
        assertTrue(empty.rows().isEmpty());
        assertTrue(empty.lowIds().isEmpty());
        assertTrue(empty.outIds().isEmpty());
        assertEquals(0,empty.attentionCount());
        for (var invalid: List.of("", "invalid","<script>","-1"))
            assertEquals(StockAlerts.Filter.ALL,StockAlerts.evaluate(ROWS,invalid).filter());
        assertEquals(StockAlerts.Filter.ALL,StockAlerts.evaluate(ROWS,null).filter());
        assertEquals(StockAlerts.Filter.LOW,StockAlerts.evaluate(ROWS," LOW ").filter());
    }

    private static List<String> ids(String filter) {
        return StockAlerts.evaluate(ROWS,filter).rows().stream().map(Row::id).toList();
    }
}
