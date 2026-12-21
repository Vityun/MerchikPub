package ua.com.merchik.merchik.Activities.PremiumActivity.PremiumTable;

import java.util.Locale;
import java.util.function.Consumer;

import ua.com.merchik.merchik.Options.Controls.PremiumPercentagePolicy;
import ua.com.merchik.merchik.Utils.text.MvsLinkedTextFormatter;
import ua.com.merchik.merchik.data.RetrofitResponse.models.PremiumResponse;
import ua.com.merchik.merchik.data.RetrofitResponse.tables.Premial.PremiumPremium.Detailed;

final class PremiumBasisFormatter {
    private static final String LOAD_ERROR =
            "Дані отримати не вийшло. Повторіть спробу або зверніться до вашого керівника.";
    private static final String NO_BASIS = "Сервер не повернув опис підстави нарахування або зниження.";

    private PremiumBasisFormatter() {
    }

    static final class Breakdown {
        final String table;
        final String note;

        Breakdown(String table, String note) {
            this.table = table;
            this.note = note;
        }
    }

    static Breakdown breakdown(Detailed row, PremiumAdjustments.Adjustment adjustment,
                               double cashZakaz, Double cashPenalty) {
        StringBuilder table = new StringBuilder("План:\t").append(money(row.sumPlan));
        String note = "";
        if (adjustment != null && adjustment.percent != 0) {
            int percent = adjustment.percent;
            double base = cashZakaz > 0 && Double.isFinite(cashZakaz) ? cashZakaz : row.sumPlan;
            String estimate = base > 0 && Double.isFinite(base)
                    ? (percent > 0 ? "+" : "-") + String.format(Locale.getDefault(), "%.2f грн",
                    PremiumPercentagePolicy.amount(base, percent)) : "немає даних";
            if (percent > 0) {
                table.append("\nНадбавка (+").append(percent).append("%):\t").append(estimate);
                note = adjustment.noReclamations ? "Розрахункова надбавка за роботу без рекламацій."
                        : "Розрахункова надбавка за низький відсоток рекламацій.";
            } else {
                // The visit's total deduction must not be increased by the option estimate.
                note = "Розрахункове зниження за рекламації (" + percent + "%): " + estimate + ".";
            }
        }
        table.append("\nЗниження:\t").append(cashPenalty == null ? "немає даних"
                : money(cashPenalty == 0 ? 0 : -Math.abs(cashPenalty)));
        table.append("\nФакт:\t").append(money(row.prihod));
        return new Breakdown(table.toString(), note);
    }

    private static String money(double amount) {
        return Double.isFinite(amount) ? String.format(Locale.getDefault(), "%.2f грн", amount) : "немає даних";
    }

    static Result format(PremiumResponse response, String fallbackTitle, Consumer<String> diagnostic) {
        String title = nonNull(fallbackTitle);
        if (response == null || !Boolean.TRUE.equals(response.state)) {
            diagnostic.accept(response == null ? "body=null" : "state=" + response.state
                    + ", error=" + MvsLinkedTextFormatter.logValue(response.error));
            return new Result(title, LOAD_ERROR);
        }
        if (response.result_list == null || response.result_list.isEmpty()) {
            diagnostic.accept("result_list=" + (response.result_list == null ? "null" : "empty"));
            return new Result(title, NO_BASIS);
        }
        StringBuilder text = new StringBuilder();
        boolean titleSelected = false;
        for (int index = 0; index < response.result_list.size(); index++) {
            PremiumResponse.Result item = response.result_list.get(index);
            if (item == null) {
                diagnostic.accept("row=" + index + ", item=null");
                continue;
            }
            if (!titleSelected) {
                String doc = nonNull(item.docNom).trim();
                String date = nonNull(item.docDat).trim();
                if (!doc.isEmpty() || !date.isEmpty()) {
                    title = doc + (doc.isEmpty() || date.isEmpty() ? "" : " от ") + date;
                    titleSelected = true;
                }
            }
            String basis = item.osnovanie;
            if (basis == null || basis.trim().isEmpty()) {
                diagnostic.accept("row=" + index + ", responseDoc="
                        + MvsLinkedTextFormatter.logValue(item.docNom) + ", osnovanie=empty");
                basis = NO_BASIS;
            }
            if (item.sumNZPSotrDoc != 0) text.append(item.sumNZPSotrDoc).append(" грн. ");
            text.append(basis.replace('<', '(').replace('>', ')')).append("<br><br>");
        }
        if (text.length() == 0) {
            return new Result(title, NO_BASIS);
        }
        return new Result(title, text.toString());
    }

    private static String nonNull(String value) {
        return value == null ? "" : value;
    }

    static final class Result {
        final String title;
        final String text;

        Result(String title, String text) {
            this.title = title;
            this.text = text;
        }
    }
}
