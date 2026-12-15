package ua.com.merchik.merchik.Options.Controls;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static ua.com.merchik.merchik.Options.Controls.OptionControlEndAnotherWork.isCurrentExecutor;

public class OptionControlEndAnotherWorkTest {
    @Test public void checksOnlyTheSignedInExecutorsOwnVisits() {
        int trainer = 101;
        int trainee = 202;
        assertTrue(isCurrentExecutor(trainer, trainer));
        assertFalse(isCurrentExecutor(trainee, trainer));
        assertFalse(isCurrentExecutor(trainer, trainee));
        assertTrue(isCurrentExecutor(trainee, trainee));
    }

    @Test public void missingExecutorCannotMakeUnassignedWorkBlockTheVisit() {
        assertFalse(isCurrentExecutor(0, 0));
        assertFalse(isCurrentExecutor(-1, -1));
        assertFalse(isCurrentExecutor(101, 0));
        assertFalse(isCurrentExecutor(0, 101));
    }
}
