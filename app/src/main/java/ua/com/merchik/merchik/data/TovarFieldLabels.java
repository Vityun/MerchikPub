package ua.com.merchik.merchik.data;

import java.util.List;

public final class TovarFieldLabels {
    private TovarFieldLabels() {}

    public static final String PRICE = "Ціна товару";
    public static final String PROMO_PRICE = "Поточна акційна ціна";
    public static final String PRICE_BEFORE_PROMOTION = "Ціна до акції (закреслена на ціннику)";
    public static final String FACE = "Кількість фейсів";
    public static final String EXPIRE_LEFT = "Повернення";
    public static final String AMOUNT = "Кількість на вітрині";
    public static final String UP = "Піднято зі складу";
    public static final String DT_EXPIRE = "Придатний до";
    public static final String OBOROTVED_NUM = "Залишок за обліком";
    public static final String ERROR_ID = "Помилка товару";
    public static final String AKCIYA_ID = "Акція";
    public static final String AKCIYA = "Наявність акції";
    public static final String NOTES = "Примітка до товару";

    public static final String CHOOSE_ERROR = "Оберіть помилку товару";
    public static final String ERROR_DESCRIPTION = "Опис помилки";
    public static final String DATE_HINT = "ДД.ММ.РРРР";
    public static final String CHOOSE_PROMOTION = "Оберіть тип акції";
    public static final String CHOOSE_PRESENCE = "Оберіть наявність акції";
    public static final String PROMOTION_PRESENT = "Є акція";
    public static final String PROMOTION_ABSENT = "Акції немає";
    public static final String SHELF_LENGTH = "Довжина поличного простору";
    public static final String PLANNED_FACES = "План фейсів:";
    public static final String STOCK = "Залишок:";
    public static final String STOCK_SHORT = "Зал.:";
    public static final String STOCK_DIALOG = "Залишки товару в торговій точці";
    public static final String STOCK_PHOTO = "Фото залишків товару";
    public static final String PROMOTION_PHOTO = "Фото акційного товару з цінником";
    public static final String SKIP = "Пропустити";

    // Templates are shared between visits. Never overwrite their titles for a particular theme.
    public static String forTheme(TovarOptions option, int themeId, String defaultTitle) {
        List<Integer> ids = option.getOptionId();
        if (ids == null) return defaultTitle;
        if (themeId == 1178) {
            if (ids.contains(579)) return "Ціна викупленого товару";
            if (ids.contains(578) || ids.contains(1465)) return "Кількість викупленого товару";
        }
        if (themeId == 33 && ids.contains(587)) return "Кількість замовленого товару";
        return defaultTitle;
    }
}
