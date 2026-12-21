package ua.com.merchik.merchik.Options.Controls;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import ua.com.merchik.merchik.data.Database.Room.CustomerSDB;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.RealmModels.TARCommentsDB;

import static org.junit.Assert.*;

public class ReclamationAnswerScopeTest {
    private static TasksAndReclamationsSDB task() {
        TasksAndReclamationsSDB task = new TasksAndReclamationsSDB();
        task.id = 2698692;
        task.tp = 0;
        task.author = 123;
        task.vinovnik = 252634;
        task.lastAnswerUserId = 252634;
        task.lastAnswer = "Виконано завдання на вітрині";
        task.client = "9382";
        task.dtRealPost = 100L;
        return task;
    }

    private static TARCommentsDB reply(long id, long time) {
        TARCommentsDB row = new TARCommentsDB();
        row.id = Long.toString(id);
        row.dt = Long.toString(time);
        row.who = "252634";
        row.rId = "2698692";
        row.comment = task().lastAnswer;
        return row;
    }

    @Test public void oneCurrentReplyOutOf515IncludingMissingPhotoAndLateUpdates() {
        List<TARCommentsDB> rows = new ArrayList<>();
        for (int i = 0; i < 513; ++i) {
            TARCommentsDB old = reply(4102957 + i, 1797509657);
            old.dtUpdate = 1798000000L;
            old.photo = null;
            rows.add(old);
        }
        TARCommentsDB rejected = reply(1797509633741L, 1797509633);
        rejected.comment = "Коротка відповідь";
        rejected.startUpdate = true;
        rows.add(rejected);
        TARCommentsDB current = reply(4222011, 1797509658);
        current.photo = "60440826";
        rows.add(current);
        assertEquals(515, rows.size());
        assertSame(current, ReclamationAnswerScope.currentReply(task(), rows));
        Collections.reverse(rows);
        assertSame(current, ReclamationAnswerScope.currentReply(task(), rows));
    }

    @Test public void noFallbackToAnotherAuthorTaskOrObsoleteAnswer() {
        TARCommentsDB other = reply(20, 30);
        other.who = "1";
        TARCommentsDB elsewhere = reply(21, 31);
        elsewhere.rId = "2";
        TARCommentsDB past = reply(22, 32);
        past.comment = "Попередній коментар";
        assertNull(ReclamationAnswerScope.currentReply(task(), Arrays.asList(other, elsewhere, past)));
    }

    @Test public void oldPhotoDoesNotHideNewLocalReplyAtSameSecond() {
        TARCommentsDB older = reply(4102957, 1797509657);
        older.photo = "60440826";
        TARCommentsDB current = reply(1797509657555L, 1797509657);
        current.startUpdate = true;
        assertSame(current, ReclamationAnswerScope.currentReply(task(), Arrays.asList(current, older)));
    }

    @Test public void optionalFutureAndClientSpecificRepliesAreExcluded() {
        TasksAndReclamationsSDB task = task();
        CustomerSDB customer = new CustomerSDB();
        customer.reclReplyMode = 0;
        assertTrue(ReclamationAnswerScope.applies(task, 100, "8804", customer));
        customer.reclReplyMode = 1;
        assertFalse(ReclamationAnswerScope.applies(task, 100, "8804", customer));
        assertTrue(ReclamationAnswerScope.applies(task, 100, "9382", customer));
        assertFalse(ReclamationAnswerScope.applies(task, 99, "9382", customer));
        task.noNeedReply = 1;
        assertFalse(ReclamationAnswerScope.applies(task, 100, "9382", customer));
    }

    @Test public void onlyExecutorsOwnCurrentAnswerBelongsInConduct() {
        TasksAndReclamationsSDB task = task();
        assertTrue(ReclamationAnswerScope.hasAnswerBy(task, 252634));
        assertFalse(ReclamationAnswerScope.hasAnswerBy(task, 1));
        task.author = 252634;
        assertFalse(ReclamationAnswerScope.hasAnswerBy(task, 252634));
        task.tp = 1;
        assertTrue(ReclamationAnswerScope.hasAnswerBy(task, 252634));
        task.lastAnswer = "";
        assertFalse(ReclamationAnswerScope.hasAnswerBy(task, 252634));
    }
}
