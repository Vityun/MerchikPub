package ua.com.merchik.merchik.data;

import org.junit.Test;

import java.util.List;
import java.util.Map;

import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.PromotionRequisite;
import ua.com.merchik.merchik.Options.Options;

import static org.junit.Assert.assertEquals;

public class TovarFieldLabelsTest {
    @Test public void editorFieldsKeepTheirOrderCodesAndBadges() {
        List<TovarOptions> options = Options.getTovarOptins();
        assertEquals(List.of("price", "price_before_promotion", "face", "expire_left", "amount", "up",
                        "dt_expire", "oborotved_num", "error_id", "akciya_id", "akciya", "notes"),
                options.stream().map(TovarOptions::getOrderField).toList());
        assertEquals(List.of("Ц", "@", "Ф", "В", "К", "П", "Д", "О", "Ш", "А", "Н", "П"),
                options.stream().map(TovarOptions::getOptionShort).toList());
        assertEquals("Кількість фейсів", options.get(2).getOptionLong());
        assertEquals("Залишок за обліком", options.get(7).getOptionLong());
        assertEquals("Помилка товару", options.get(8).getOptionLong());
    }

    @Test public void visitTitlesDoNotLeakIntoOtherVisits() {
        List<TovarOptions> options = Options.getTovarOptins();
        TovarOptions price = options.get(0);
        TovarOptions amount = options.get(4);
        assertEquals("Ціна викупленого товару", TovarFieldLabels.forTheme(price, 1178, price.getOptionLong()));
        assertEquals("Кількість викупленого товару", TovarFieldLabels.forTheme(amount, 1178, amount.getOptionLong()));
        assertEquals("Кількість замовленого товару", TovarFieldLabels.forTheme(amount, 33, amount.getOptionLong()));
        assertEquals("Ціна товару", TovarFieldLabels.forTheme(price, 0, price.getOptionLong()));
        assertEquals("Кількість на вітрині", TovarFieldLabels.forTheme(amount, 0, amount.getOptionLong()));
    }

    @Test public void promotionChoicesKeepTheirStoredIds() {
        Map<Integer, String> choices = PromotionRequisite.presence();
        assertEquals("Оберіть наявність акції", choices.get(0));
        assertEquals("Є акція", choices.get(1));
        assertEquals("Акції немає", choices.get(2));
    }
}
