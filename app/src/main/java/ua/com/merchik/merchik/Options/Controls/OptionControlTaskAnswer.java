package ua.com.merchik.merchik.Options.Controls;

import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.View;

import androidx.annotation.RequiresApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import ua.com.merchik.merchik.Activities.TaskAndReclamations.TARActivity;
import ua.com.merchik.merchik.Activities.TaskAndReclamations.TasksActivity.TARCommentPhoto;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.OptionControl;
import ua.com.merchik.merchik.Options.Options;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.Database.Room.UsersSDB;
import ua.com.merchik.merchik.data.OptionMassageType;
import ua.com.merchik.merchik.data.RealmModels.AppUsersDB;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;
import ua.com.merchik.merchik.data.RealmModels.ThemeDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.data.TarReplyDraft;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.AppUserRealm;
import ua.com.merchik.merchik.database.realm.tables.ReportPrepareRealm;
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm;

/**
 * Опция контроля 135329
 * Контроль наличия ответа на Задачу
 */
public class OptionControlTaskAnswer<T> extends OptionControl {

    public int OPTION_CONTROL_TASK_ANSWER_ID = 135329;

    private WpDataDB wpDataDB;
    private UsersSDB usersSDB;

    private AppUsersDB appUsersDB;

    private int userId, taskCount;

    public boolean signal = false;

    public OptionControlTaskAnswer(Context context, T document, OptionsDB optionDB, OptionMassageType msgType, Options.NNKMode nnkMode, UnlockCodeResultListener unlockCodeResultListener) {
        try {
            this.context = context;
            this.document = document;
            this.optionDB = optionDB;
            this.msgType = msgType;
            this.nnkMode = nnkMode;
            this.unlockCodeResultListener = unlockCodeResultListener;

            getDocumentVar();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                enableCorrectionList(this::executeOption);
                executeOption();
            }
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "OptionControlTaskAnswer", "Exception e: " + e);
        }
    }

    private void getDocumentVar() {
        if (document instanceof WpDataDB) {
            wpDataDB = (WpDataDB) document;

            userId = wpDataDB.getUser_id();

            usersSDB = SQL_DB.usersDao().getById(userId);
            appUsersDB = AppUserRealm.getAppUserById(userId);
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.N)
    private void executeOption() {
        int tasks = 0, checkedComments = 0, tasksMissingPhoto = 0;
        String dad2 = "unknown";
        try {
            dad2 = String.valueOf(wpDataDB.getCode_dad2());
            List<TasksAndReclamationsSDB> result = new ArrayList<>();
            List<TasksAndReclamationsSDB> tarList = ReclamationAnswerScope.candidates(wpDataDB, 1);
            if (tarList == null) {
                Globals.writeToMLOG("ERROR", "OptionControlTaskAnswer/executeOption", "dad2=" + dad2 + ", tarList=null");
                return;
            }
            tasks = tarList.size();

            for (TasksAndReclamationsSDB item : ReclamationAnswerScope.applicable(wpDataDB, tarList)) {
                ThemeDB theme = ThemeRealm.getThemeById(String.valueOf(item.themeId));

                if (theme != null && "2".equals(theme.getTp())) {
                    boolean isAuthor = Objects.equals(item.author, item.lastAnswerUserId);
                    int missing = TarReplyDraft.missingCharacters(item.lastAnswer);
                    if (item.lastAnswer == null || item.lastAnswer.isEmpty() || !Objects.equals(userId, item.lastAnswerUserId)) {
                        String msg = context.getString(R.string.option_control_135329_not_write_tar_comment);
                        // todo создать и заполнить данные для сообщения пользователю
                        // Признак ошибки = 1
                        // Номер задачи
                        massageToUser = msg;
                        spannableStringBuilder.append(msg).append(": ").append(createLinkedString(item.id1c, item.id)).append("\n");

                        result.add(item);

                    } else if (!isAuthor && (missing > 0 || countChar(item.lastAnswer, ' ') < 2)) {
                        String msg = missing > 0
                                ? context.getString(R.string.option_control_135329_so_short_tar_comment, TarReplyDraft.MIN_LENGTH)
                                : context.getString(R.string.option_control_135329_two_space_tar_comment);
                        massageToUser = msg;
                        spannableStringBuilder.append(msg).append(": ").append(createLinkedString(item.id1c, item.id)).append("\n");
                        result.add(item);

                    } else if (theme.need_photo == 1) {
                        String msg = context.getString(R.string.option_control_135329_no_photo);
                        TARCommentsDB reply = ReclamationAnswerScope.currentReply(item);
                        if (reply != null) checkedComments++;
                        boolean missingPhoto = !checkHavePhoto(reply);
                        String comm = missingPhoto && reply != null ? reply.getComment() : "";


                        if (!comm.equals("")) {
                            tasksMissingPhoto++;
                            spannableStringBuilder.append("Для даної теми ви повинні додати ФотоЗвіт до коментаря: <")
                                    .append(comm).append("> (").append(createLinkedString(item.id1c, item.id)).append(" от ").append(Clock.getHumanTimeSecPattern(item.dtRealPost / 1000, "dd-MM")).append(")").append("\n");

                            result.add(item);
                        } else if (missingPhoto) {
                            tasksMissingPhoto++;
                            massageToUser = msg;
                            spannableStringBuilder.append(msg).append(": ").append(createLinkedString(item.id1c, item.id)).append("\n");

                            result.add(item);
                        }

                    } else if (theme.need_report == 1) {

                        long timeCreateTAR = item.dtRealPost;
                        List<ReportPrepareDB> rp = ReportPrepareRealm.getRPLastChange(item.client, String.valueOf(item.addr), timeCreateTAR);


                        if (rp == null || rp.isEmpty()) {
                            String msg = context.getString(R.string.option_control_135329_no_detailed_report);
                            massageToUser = msg;
                            spannableStringBuilder.append(msg).append(": ").append(createLinkedString(item.id1c, item.id)).append("\n");

                            result.add(item);
                        }
                    }
                }
            }

            taskCount = result.size(); // Число задач по которым возникли проблемы.
            // Блокировка
//            signal = taskCount > 0;

            if (tarList.size() == 0) {
                spannableStringBuilder.append("Активных задач по клиенту(ам) нет.");
                signal = false;
            } else if (result.size() == 0) {
                spannableStringBuilder.append("Обнаружено ").append(String.valueOf(result.size())).append(" активных задач с ответами. Замечаний нет.");
                signal = false;
            } else if (appUsersDB != null && !appUsersDB.user_work_plan_status.equals("foreign") && usersSDB.reportDate20 == null && usersSDB.reportCount < 20) {
                spannableStringBuilder.append("Исполнитель ").append(usersSDB.fio).append(" еще не провел своего 20-го отчета.");
                signal = false;
            } else {
                spannableStringBuilder.append("\n").append("Есть замечание по ответам на ").append(String.valueOf(result.size())).append(" активных задач. Вы должны сперва исправить " +
                        "замечания, затем написать ответ на указанные задачи, а потом проводить данный документ!");
                signal = true;
            }


            RealmManager.INSTANCE.executeTransaction(realm -> {
                if (optionDB != null) {
                    if (signal) {
                        double penalty = calculatePenalty(wpDataDB);
                        optionDB.setIsSignal("1");
                        optionDB.setSumPenalty(String.valueOf(penalty));
                    } else {
                        optionDB.setIsSignal("2");
                        optionDB.setSumPenalty("0.00");
                    }
                    realm.insertOrUpdate(optionDB);
                }
            });

            setIsBlockOption(signal);    // Установка блокирует ли опция работу приложения или нет

            checkUnlockCode(optionDB);
            Globals.writeToMLOG("INFO", "OptionControlTaskAnswer/summary",
                    "dad2=" + dad2 + ", option=135329, mode=" + nnkMode + ", tasks=" + tasks
                            + ", checkedComments=" + checkedComments + ", tasksMissingPhoto=" + tasksMissingPhoto
                            + ", problems=" + taskCount + ", signal=" + signal);
        } catch (Exception e) {
            e.printStackTrace();
            Globals.writeToMLOG("ERROR", "OptionControlTaskAnswer/executeOption/Exception",
                    "dad2=" + dad2 + ", tasks=" + tasks + ", checkedComments=" + checkedComments + ", error=" + e);
        }
    }

    public int problemTaskCount() {
        return taskCount;
    }

    private boolean checkHavePhoto(TARCommentsDB comment) {
        return TARCommentPhoto.hasPhoto(comment);
    }

    private SpannableString createLinkedString(String msg, int id) {
        if (msg.equals("")) {
            msg = String.valueOf(id);
        }

        SpannableString res = new SpannableString(msg);

        try {
            ClickableSpan clickableSpan = new ClickableSpan() {
                @Override
                public void onClick(View textView) {
                    Intent intent = new Intent(context, TARActivity.class);
                    intent.putExtra("TAR_ID", id);
                    context.startActivity(intent);
                }

                @Override
                public void updateDrawState(TextPaint ds) {
                    super.updateDrawState(ds);
                    ds.setUnderlineText(false);
                }
            };
            int count = msg.length();
            res.setSpan(clickableSpan, 0, count, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "OptionControlTaskAnswer/createLinkedString/Exception", "Exception e: " + e);
        }
        return res;
    }

    // helper
    public static int countChar(String s, char ch) {
        int count = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == ch) count++;
        }
        return count;
    }
}
