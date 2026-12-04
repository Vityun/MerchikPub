package ua.com.merchik.merchik.Options.Controls;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import com.google.gson.JsonObject;

import java.util.Date;

import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.Buttons.OptionButtonPercentageOfThePrize;
import ua.com.merchik.merchik.Options.OptionControl;
import ua.com.merchik.merchik.Options.Options;
import ua.com.merchik.merchik.data.OptionMassageType;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.RealmManager;

/**
 * 17.01.23.
 * Опция Контроля: Процент Премии (135061)
 * <p>
 * Функция рассчитывает процент премии исполнителю (от стоимости, которую платит клиент) в
 * зависимости от качества работы (количества рекламаций за 15 дней от Дат)
 */
public class OptionControlPercentageOfThePrize<T> extends OptionControl {
    public int OPTION_CONTROL_PERCENTAGE_OF_THE_PRIZE_ID = 135061;

    // option data
    public boolean signal = false;
    private final PremiumCalculation calc = new PremiumCalculation();
    private Date dt;
    private int percent;
    private float rez = 0.75f;
    private boolean resultSaved;
    private String calculationStage = "document";
    private String calculationDecision = "NOT_CALCULATED";

    public OptionControlPercentageOfThePrize(Context context, T document, OptionsDB optionDB, OptionMassageType msgType, Options.NNKMode nnkMode, UnlockCodeResultListener unlockCodeResultListener) {
        try {
            this.context = context;
            this.document = document;
            this.optionDB = optionDB;
            this.msgType = msgType;
            this.nnkMode = nnkMode;
            this.unlockCodeResultListener = unlockCodeResultListener;
            getDocumentVar();
            if (wpDataDB != null && dt == null) {
                writeCalculationLog(null);
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                executeOption();
            } else {
                calculationDecision = "UNSUPPORTED_SDK";
                writeCalculationLog(null);
                StringBuilder sb = new StringBuilder();
                sb.append("Build.VERSION.SDK_INT: ").append(Build.VERSION.SDK_INT).append("  Build.VERSION_CODES.N: ").append(Build.VERSION_CODES.N);
                Globals.writeToMLOG("INFO", "OptionControlPercentageOfThePrize", "sb: " + sb);
            }
        }catch (Exception e){
            if ("NOT_CALCULATED".equals(calculationDecision)) calculationDecision = "CALCULATION_EXCEPTION";
            writeCalculationLog(e);
            logOptionError("init/executeOption", e);
            Log.e("test_135412", "Exception e: " + e);
            e.printStackTrace();
        }
    }

    private void getDocumentVar() {
        if (document instanceof WpDataDB) {
            WpDataDB wp = (WpDataDB) document;
            wpDataDB = wp;

            dt = wp.getDt();
            if (dt == null) calculationDecision = "DOCUMENT_DATE_MISSING";
            if (dt != null) calc.read(RealmManager.INSTANCE, SQL_DB, dt, wp.getUser_id(), Globals.userId);
        }
    }

    private void executeOption() {
        if (wpDataDB == null || dt == null || calc.usersSDB == null) {
            calculationDecision = wpDataDB == null ? "VISIT_MISSING"
                    : dt == null ? "DOCUMENT_DATE_MISSING" : "EXECUTOR_MISSING";
            Globals.writeToMLOG(
                    "ERROR",
                    "OptionControlPercentageOfThePrize/executeOption",
                    "required data is null, wpDataDB=" + wpDataDB + ", dt=" + dt + ", usersSDB=" + calc.usersSDB
            );
            signal = false;
            saveOptionResultInDB();
            setIsBlockOption(false);
            return;
        }

        calculationStage = "presentation";
        calculationDecision = calc.decision.name();
        percent = calc.decision.percent;
        signal = percent < 0;
        rez += percent / 100f;

        OptionButtonPercentageOfThePrize buttonOption = new OptionButtonPercentageOfThePrize<>(context, document, optionDB, msgType, nnkMode);
        buttonOption.date = " з " + Clock.getHumanTimeSecPattern(calc.dateFrom / 1000, "dd-MM-yy")
                + " по " + Clock.getHumanTimeSecPattern(calc.dateTo / 1000, "dd-MM-yy");
        buttonOption.kps = calc.reportsCount;
        buttonOption.reclam = calc.reclamationCount;
        buttonOption.reclamPer = calc.percentReclamation;
        buttonOption.maxPer = calc.percentReclamationConst;
        buttonOption.bonus = percent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            buttonOption.executeOption();
            spannableStringBuilder = buttonOption.getMsg();
        }


        saveOptionResultInDB();

        calculationStage = "blocking/unlock";
        if (signal) {
            if (optionDB.getBlockPns().equals("1")) {
                setIsBlockOption(signal);
                spannableStringBuilder.append("\n\n").append("Документ проведен не буде!");
            } else {
                spannableStringBuilder.append("\n\n").append("Ви можете отримати Преміальні БІЛЬШЕ, якщо будете отримувати менше рекламацій.");
            }
        }
        checkUnlockCode(optionDB);
    }


    /**
     * Сохранение данных об опции контроля в БД
     */
    private void saveOptionResultInDB() {
        calculationStage = "save";
        RealmManager.INSTANCE.executeTransaction(realm -> {
            Log.e("OptionControlPercentageOfThePrize","signal: " + signal);
            if (optionDB != null) {
                if (signal) {
                    String penalty = "0.00";
                    if (wpDataDB != null) {
                        penalty = PremiumPercentagePolicy.penalty(wpDataDB.getCash_zakaz(), percent);
                    } else {
                        Globals.writeToMLOG(
                                "ERROR",
                                "OptionControlPercentageOfThePrize/saveOptionResultInDB",
                                "wpDataDB is null, optionId=" + optionDB.getOptionId() + ", codeDad2=" + optionDB.getCodeDad2()
                        );
                    }
                    optionDB.setIsSignal("1");
                    optionDB.setSumPenalty(penalty);
                } else {
                    optionDB.setIsSignal("2");
                    optionDB.setSumPenalty("0.00");
                }

                optionDB.setPercent(String.valueOf(rez));
                optionDB.setPrice(String.valueOf(calc.percentReclamationConst));
                optionDB.setAmountMin(calc.reclamationCount != null ? String.valueOf(calc.reclamationCount) : "0");
                optionDB.setAmountMax(String.valueOf(percent));

                realm.insertOrUpdate(optionDB);
            }
        });
        resultSaved = optionDB != null;
        calculationStage = resultSaved ? "saved" : "option_missing";
        writeCalculationLog(null);
    }

    private void writeCalculationLog(Exception error) {
        try {
            JsonObject log = new JsonObject();
            log.addProperty("control_id", OPTION_CONTROL_PERCENTAGE_OF_THE_PRIZE_ID);
            log.addProperty("stage", "document".equals(calculationStage) ? calc.stage : calculationStage);
            log.addProperty("mode", nnkMode != null ? nnkMode.name() : null);
            log.addProperty("dad2", wpDataDB != null ? String.valueOf(wpDataDB.getCode_dad2())
                    : optionDB != null ? optionDB.getCodeDad2() : null);
            log.addProperty("document", wpDataDB != null ? wpDataDB.getDoc_num_otchet() : null);
            log.addProperty("executor_id", wpDataDB != null ? wpDataDB.getUser_id() : null);
            log.addProperty("current_user_id", Globals.userId);
            log.add("document_date", PremiumPercentageDiagnostics.date(dt));
            log.addProperty("data_source", "LOCAL_DATABASES");

            JsonObject history = new JsonObject();
            history.addProperty("period_basis", "DOCUMENT_DATE");
            history.addProperty("from_offset_days", -15);
            history.addProperty("to_offset_days", -1);
            history.addProperty("bounds", "BETWEEN_INCLUSIVE");
            history.add("from", PremiumPercentageDiagnostics.date(calc.reclamationPeriod != null ? new Date(calc.dateFrom) : null));
            history.add("to", PremiumPercentageDiagnostics.date(calc.reclamationPeriod != null ? new Date(calc.dateTo) : null));
            history.addProperty("reclamations_date_field", "dt_real_post");
            history.addProperty("reclamations_bounds", "FROM_INCLUSIVE_TO_EXCLUSIVE");
            history.addProperty("reclamations_from_seconds", calc.reclamationPeriod != null ? calc.reclamationPeriod.fromSeconds : null);
            history.addProperty("reclamations_to_exclusive_seconds", calc.reclamationPeriod != null ? calc.reclamationPeriod.toExclusiveSeconds : null);
            history.addProperty("reports_status", 1);
            history.addProperty("reports_count", calc.reportsCount);
            history.addProperty("reclamations_type", 0);
            history.addProperty("reclamations_vinovnik_id", calc.reclamationUserId);
            history.addProperty("reclamations_source_was_null", calc.reclamationSourceWasNull);
            history.addProperty("reclamations_raw", calc.sourceReclamationCount);
            history.addProperty("reclamations_count", calc.reclamationCount);
            history.addProperty("reclamations_excluded", calc.reclamationCount != null && calc.sourceReclamationCount != null
                    ? calc.sourceReclamationCount - calc.reclamationCount : null);
            history.add("report_date_20", PremiumPercentageDiagnostics.date(calc.usersSDB != null ? calc.usersSDB.reportDate20 : null));
            history.addProperty("reclamation_filter", "dt_real_post_seconds > report_date_20_seconds; missing report_date_20 excludes all");
            history.addProperty("reclamation_percent", calc.percentReclamation);
            log.add("history", history);

            JsonObject threshold = new JsonObject();
            threshold.addProperty("department", calc.usersSDB != null ? calc.usersSDB.department : null);
            threshold.addProperty("type", calc.thresholdType);
            threshold.addProperty("rows", calc.thresholdRowCount);
            threshold.addProperty("source", calc.thresholdRowCount == null ? "NOT_LOADED" : calc.thresholdRow != null ? "DATABASE" : "DEFAULT");
            threshold.addProperty("row_id", calc.thresholdRow != null ? calc.thresholdRow.id : null);
            threshold.add("row_date", PremiumPercentageDiagnostics.date(calc.thresholdRow != null ? calc.thresholdRow.dt : null));
            threshold.addProperty("row_percent", calc.thresholdRow != null && calc.thresholdRow.percent != null ? calc.thresholdRow.percent.toString() : null);
            threshold.addProperty("percent", calc.percentReclamation != null ? String.valueOf(calc.percentReclamationConst) : null);
            log.add("threshold", threshold);
            log.add("result", PremiumPercentageDiagnostics.result(wpDataDB != null ? wpDataDB.getCash_zakaz() : null,
                    percent, calc.decision != null, calculationDecision));
            log.addProperty("signal", signal);
            log.addProperty("coefficient", rez);
            log.addProperty("result_saved", resultSaved);
            if (resultSaved) {
                JsonObject stored = new JsonObject();
                stored.addProperty("amountMax", optionDB.getAmountMax());
                stored.addProperty("sumPenalty", optionDB.getSumPenalty());
                stored.addProperty("percent", optionDB.getPercent());
                stored.addProperty("price", optionDB.getPrice());
                stored.addProperty("amountMin", optionDB.getAmountMin());
                log.add("stored", stored);
            }
            if (error != null) log.addProperty("error_class", error.getClass().getName());
            Globals.writeToMLOG(error != null ? "ERROR" : "INFO", "PremiumPercentage/calculation", log.toString());
        } catch (Exception loggingError) {
            // Diagnostics must not interrupt the option calculation or its persistence.
            Log.e("PremiumPercentage", "Calculation diagnostics failed", loggingError);
        }
    }

}
