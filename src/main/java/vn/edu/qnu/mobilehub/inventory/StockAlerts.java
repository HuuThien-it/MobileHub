package vn.edu.qnu.mobilehub.inventory;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import vn.edu.qnu.mobilehub.catalog.ProductService.Row;

/** EX-03: a read-only projection of the same inventory rows shown on the page. */
public final class StockAlerts {
    public static final long THRESHOLD = 5;

    private StockAlerts() {}

    public enum Filter {
        ALL, ATTENTION, LOW, OUT;

        static Filter from(String raw) {
            if (raw == null) return ALL;
            return switch (raw.strip().toLowerCase(Locale.ROOT)) {
                case "attention" -> ATTENTION;
                case "low" -> LOW;
                case "out" -> OUT;
                default -> ALL;
            };
        }

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public record Overview(Filter filter, long threshold, Set<String> lowIds,
                           Set<String> outIds, List<Row> rows) {
        public int attentionCount() { return lowIds.size() + outIds.size(); }
    }

    public static Overview evaluate(List<Row> products, String rawFilter) {
        Filter filter = Filter.from(rawFilter);
        Set<String> lowIds = products.stream().filter(StockAlerts::eligible)
                .filter(p -> p.stock() > 0 && p.stock() <= THRESHOLD)
                .map(Row::id).collect(Collectors.toUnmodifiableSet());
        Set<String> outIds = products.stream().filter(StockAlerts::eligible)
                .filter(p -> p.stock() == 0)
                .map(Row::id).collect(Collectors.toUnmodifiableSet());
        List<Row> rows = products.stream().filter(p -> switch (filter) {
            case ALL -> true;
            case ATTENTION -> lowIds.contains(p.id()) || outIds.contains(p.id());
            case LOW -> lowIds.contains(p.id());
            case OUT -> outIds.contains(p.id());
        }).toList();
        return new Overview(filter, THRESHOLD, lowIds, outIds, rows);
    }

    private static boolean eligible(Row product) {
        return product.active() && !product.missingStock() && product.stock() >= 0;
    }
}
