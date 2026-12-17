package ua.com.merchik.merchik.ServerExchange;

import java.util.List;
import java.util.Objects;

import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import ua.com.merchik.merchik.data.Database.Room.AchievementsSDB;
import ua.com.merchik.merchik.data.Database.Room.EKL_SDB;
import ua.com.merchik.merchik.data.Database.Room.Planogram.PlanogrammVizitShowcaseSDB;
import ua.com.merchik.merchik.data.Database.Room.TasksAndReclamationsSDB;
import ua.com.merchik.merchik.data.Database.Room.VoteSDB;
import ua.com.merchik.merchik.data.Database.Room.WPDataPauseSDB;
import ua.com.merchik.merchik.database.room.AppDatabase;

/** Detached Room inputs for one upload step. Never pass a Realm object or the live journal to IO. */
final class VisitRoomRows {
    private final int address;
    private final String client;
    final List<TasksAndReclamationsSDB> tasks;
    final List<AchievementsSDB> achievements;
    final List<PlanogrammVizitShowcaseSDB> planograms;
    final List<VoteSDB> votes;
    final List<WPDataPauseSDB> pauses;
    final List<EKL_SDB> ekl;

    VisitRoomRows(AppDatabase db, long dad2, int address, String client, int user) {
        this.address = address;
        this.client = client;
        tasks = db.tarDao().getForVisitUpload(dad2, address, client, user);
        achievements = db.achievementsDao().getByDad2(dad2);
        planograms = db.planogrammVizitShowcaseDao().getByCodeDad2(dad2);
        votes = db.votesDao().getByDad2(dad2);
        pauses = db.wpDataPauseDao().getAllByDad2(dad2);
        ekl = db.eklDao().getByDad2(dad2);
    }

    static Single<VisitRoomRows> readAsync(AppDatabase db, long dad2, int address, String client, int user) {
        return Single.fromCallable(() -> new VisitRoomRows(db, dad2, address, client, user))
                .subscribeOn(Schedulers.io());
    }

    boolean matches(int address, String client) {
        return this.address == address && Objects.equals(this.client, client);
    }
}
