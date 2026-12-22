package ua.com.merchik.merchik.database.realm;

import android.util.Log;

import io.realm.DynamicRealm;
import io.realm.RealmMigration;
import io.realm.RealmObjectSchema;
import io.realm.RealmSchema;
import ua.com.merchik.merchik.Globals;

// Example migration adding a new class
public class MyMigration implements RealmMigration {
    static boolean requiresSyncReset(long oldVersion, long newVersion) {
        // 38 -> 39 adds only a local RP flag. There is no server field to backfill.
        return oldVersion < newVersion && !(oldVersion == 38 && newVersion == 39);
    }

    @Override
    public void migrate(DynamicRealm realm, long oldVersion, long newVersion) {

        // DynamicRealm exposes an editable schema
        RealmSchema schema = realm.getSchema();

        Log.e("MyMigration", "oldVersion: " + oldVersion);
        Log.e("MyMigration", "newVersion: " + newVersion);

        if (requiresSyncReset(oldVersion, newVersion)) {
            RealmManager.markRealmSchemaMigrated();
        }

        if (oldVersion == 7) {
            schema.get("StackPhotoDB")
                    .addField("dt", Long.class)
                    .addField("approve", Integer.class);
            oldVersion++;
        }

        if (oldVersion == 8) {
            schema.get("WpDataDB")
                    .addField("startUpdate", boolean.class);
            oldVersion++;
        }

        if (oldVersion == 9) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");
            wpDataSchema.addField("wp_id", long.class)
                    .transform(obj -> obj.setLong("wp_id", obj.getInt("ID")))
                    .removeField("ID")
                    .renameField("wp_id", "ID")
                    .addPrimaryKey("ID");

            RealmObjectSchema reportSchema = schema.get("ReportPrepareDB");
            reportSchema.addField("rp_id", long.class)
                    .transform(obj -> obj.setLong("rp_id", obj.getInt("iD")))
                    .removeField("iD")
                    .renameField("rp_id", "iD")
                    .addPrimaryKey("iD");
            oldVersion++;
        }

        if (oldVersion == 10) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");
            wpDataSchema.addField("wp_id", long.class)
                    .transform(obj -> obj.setLong("wp_id", obj.getInt("ID")))
                    .removeField("ID")
                    .renameField("wp_id", "ID")
                    .addPrimaryKey("ID");

            RealmObjectSchema reportSchema = schema.get("ReportPrepareDB");
            reportSchema.addField("rp_id", Long.class)
                    .transform(obj -> obj.setLong("rp_id", obj.getInt("iD")))
                    .removeField("iD")
                    .renameField("rp_id", "iD")
                    .addPrimaryKey("iD");
            oldVersion++;
        }

        if (oldVersion == 11) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");
            wpDataSchema.addField("wp_duration", long.class)
                    .transform(obj -> obj.setLong("wp_duration", obj.getInt("duration")))
                    .removeField("duration")
                    .renameField("wp_duration", "duration");

            oldVersion++;
        }

        if (oldVersion == 12) {
            RealmObjectSchema schemaRP = schema.get("ReportPrepareDB");

            schemaRP.addField("facesPlan", Integer.class);

            oldVersion++;
        }

        if (oldVersion == 13) {
            RealmObjectSchema schemaWp = schema.get("WpDataDB");

            schemaWp.addField("ptt_user_id", Integer.class);
            schemaWp.addField("sku_plan", Double.class);
            schemaWp.addField("sku_fact", Double.class);
            schemaWp.addField("oos", Double.class);

            oldVersion++;
        }

//        if (oldVersion == 0 || oldVersion == 15){
//            RealmObjectSchema schemaAR = schema.get("AdditionalRequirementsMarkDB");
//
//            schemaAR.addField("comment", String.class);
//
//            oldVersion=newVersion;
//        }

        if (oldVersion == 15 || oldVersion == 16) {
            RealmObjectSchema wpDataDB = schema.get("WpDataDB");

            wpDataDB.addField("cash_fact", Double.class);
            wpDataDB.addField("cash_penalty", Double.class);

            oldVersion = newVersion;
        }

        if (oldVersion == 10 || oldVersion == 11 || oldVersion == 12 || oldVersion == 13 || oldVersion == 14 || oldVersion == 15 || oldVersion == 16) {
            RealmObjectSchema schemaTovar = schema.get("TovarDB");

            Globals.writeToMLOG("ERROR", "MyMigration/old_to_17", "oldVersion: " + oldVersion + " /newVersion: " + newVersion);

            if (schemaTovar != null) {
                schemaTovar.addField("height", Double.class);
                schemaTovar.addField("width", Double.class);
                schemaTovar.addField("depth", Double.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/old_to_17", "schemaTovar is null");
            }

            oldVersion++;

            /**/
        }


        if (oldVersion == 11 || oldVersion == 12 || oldVersion == 13 || oldVersion == 14 || oldVersion == 15 || oldVersion == 16 || oldVersion == 17) {
            RealmObjectSchema schemaStackPhoto18 = schema.get("StackPhotoDB");

            Globals.writeToMLOG("ERROR", "MyMigration/old_to_18", "oldVersion: " + oldVersion + " /newVersion: " + newVersion);

            if (schemaStackPhoto18 != null) {
                schemaStackPhoto18.addField("tovar_id", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/old_to_18", "schemaTovar is null");
            }

            oldVersion++;
        }


        if (oldVersion >= 10 && oldVersion <= 18) {
            RealmObjectSchema reportPrepareDBSchema = schema.get("ReportPrepareDB");

            if (reportPrepareDBSchema != null) {
                // Добавляем новый столбец akciya_plan_id
                reportPrepareDBSchema.addField("akciya_plan_id", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "ReportPrepareDB schema is null");
            }

            oldVersion++;
        }

        if (oldVersion == 19) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            // Добавляем новые поля
            if (wpDataSchema != null) {
                wpDataSchema
                        .addField("user_opinion_id", String.class)
                        .addField("user_opinion_author_id", String.class)
                        .addField("user_opinion_dt_update", long.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "WpDataDB schema is null");
            }

            oldVersion++; // Увеличиваем версию схемы
        }

        if (oldVersion == 20) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            // Добавляем новые поля
            if (wpDataSchema != null) {
                wpDataSchema
                        .addField("main_option_id", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "WpDataDB schema is null");
            }
            oldVersion++; // Увеличиваем версию схемы
        }

        if (oldVersion == 21) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            // Добавляем новые поля
            if (wpDataSchema != null) {
                wpDataSchema
                        .addField("controller_opinion_id", String.class)
                        .addField("controller_opinion_author_id", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "WpDataDB schema is null");
            }
            oldVersion++; // Увеличиваем версию схемы
        }

        if (oldVersion == 22) {
            RealmObjectSchema additionalRequirementsDB = schema.get("AdditionalRequirementsDB");

            // Добавляем новые поля
            if (additionalRequirementsDB != null) {
                additionalRequirementsDB
                        .addField("main_option_id", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "AdditionalRequirementsDB schema is null");
            }
            oldVersion++; // Увеличиваем версию схемы
        }

        if (oldVersion == 23) {
            RealmObjectSchema additionalRequirementsDB = schema.get("AdditionalRequirementsDB");

            // Добавляем новые поля
            if (additionalRequirementsDB != null) {
                additionalRequirementsDB
                        .addField("amount_min", String.class)
                        .addField("amount_max", String.class);
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "AdditionalRequirementsDB schema is null");
            }
            oldVersion++; // Увеличиваем версию схемы
        }

        if (oldVersion == 24) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            // 1️⃣ Добавляем новое поле double
            wpDataSchema.addField("visit_per_week_tmp", double.class);

            // 2️⃣ Переносим данные из int в double
            wpDataSchema.transform(obj -> {
                int oldValue = obj.getInt("visit_per_week");
                obj.setDouble("visit_per_week_tmp", (double) oldValue);
            });

            // 3️⃣ Удаляем старое поле
            wpDataSchema.removeField("visit_per_week");

            // 4️⃣ Переименовываем новое поле обратно
            wpDataSchema.renameField("visit_per_week_tmp", "visit_per_week");

            oldVersion++; // Увеличиваем версию схемы
        }
        if (oldVersion == 25) {
            RealmObjectSchema log = schema.get("LogDB");
            if (log != null) {
                if (!log.hasField("obj_id2")) {
                    log.addField("obj_id2", String.class)
                            .setNullable("obj_id2", true);
                }
                if (!log.hasField("obj_id2_theme_id")) {
                    log.addField("obj_id2_theme_id", String.class)
                            .setNullable("obj_id2_theme_id", true);
                }
            }
            oldVersion++;
        }

        if (oldVersion == 26) {
            RealmObjectSchema wp = schema.get("WpDataDB");
            if (wp != null && !wp.hasField("duration_plan")) {
                wp.addField("duration_plan", String.class)
                        .setNullable("duration_plan", true);
            }
            oldVersion++;
        }

        if (oldVersion == 26) {
            RealmObjectSchema ppaSchema = schema.get("PPADB");

            if (ppaSchema != null && !ppaSchema.hasField("optionId")) {
                ppaSchema.addField("optionId", String.class);
            }

            oldVersion++;
        }

        if (oldVersion == 27) {
            RealmObjectSchema themeSchema = schema.get("ThemeDB");

            if (themeSchema != null) {
                if (!themeSchema.hasField("opros_theme")) {
                    themeSchema.addField("opros_theme", Integer.class);
                }

                if (!themeSchema.hasField("audio_filter")) {
                    themeSchema.addField("audio_filter", Integer.class);
                }

                // Для старых записей поставим дефолтные значения,
                // чтобы потом не ловить null при проверках.
                themeSchema.transform(obj -> {
                    if (obj.isNull("opros_theme")) {
                        obj.setInt("opros_theme", 0);
                    }

                    if (obj.isNull("audio_filter")) {
                        obj.setInt("audio_filter", 0);
                    }
                });
            }

            oldVersion++;
        }

        if (oldVersion == 28) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            if (wpDataSchema != null) {
                if (!wpDataSchema.hasField("pause_duration")) {
                    wpDataSchema.addField("pause_duration", int.class);
                }

                if (!wpDataSchema.hasField("pause_dt_start")) {
                    wpDataSchema.addField("pause_dt_start", long.class);
                }

                if (!wpDataSchema.hasField("pause_dt_end")) {
                    wpDataSchema.addField("pause_dt_end", long.class);
                }
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "WpDataDB schema is null");
            }

            oldVersion++;
        }

        if (newVersion >= 31) {
            RealmObjectSchema wpDataSchema = schema.get("WpDataDB");

            if (wpDataSchema != null) {
                if (!wpDataSchema.hasField("user_id_previous")) {
                    wpDataSchema.addField("user_id_previous", int.class);
                }
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "WpDataDB schema is null");
            }

            if (oldVersion < 31) {
                oldVersion = 31;
            }
        }

        if (newVersion >= 32) {
            RealmObjectSchema additionalRequirementsDB = schema.get("AdditionalRequirementsDB");

            if (additionalRequirementsDB != null) {
                if (!additionalRequirementsDB.hasField("promoTpId")) {
                    additionalRequirementsDB.addField("promoTpId", int.class)
                            .transform(obj -> obj.setInt("promoTpId", 0));
                }
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "AdditionalRequirementsDB schema is null");
            }

            if (oldVersion < 32) {
                oldVersion = 32;
            }
        }

        if (newVersion >= 34) {
            RealmObjectSchema wpData = schema.get("WpDataDB");
            if (wpData != null && !wpData.hasField("code_dad2_hash")) {
                wpData.addField("code_dad2_hash", String.class);
            }
        }

        if (newVersion >= 33) {
            RealmObjectSchema promoDB = schema.get("PromoDB");

            if (promoDB != null) {
                if (!promoDB.hasField("discountPercent")) {
                    promoDB.addField("discountPercent", int.class)
                            .transform(obj -> obj.setInt("discountPercent", 0));
                }
            } else {
                Globals.writeToMLOG("ERROR", "MyMigration/migrate", "PromoDB schema is null");
            }

            if (oldVersion < 33) {
                oldVersion = 33;
            }
        }

        if (newVersion >= 35) {
            RealmObjectSchema options = schema.get("OptionsDB");
            if (options != null && !options.hasField("indulgence")) {
                options.addField("indulgence", int.class);
            }
        }

        if (newVersion >= 36) {
            RealmObjectSchema comments = schema.get("TARCommentsDB");
            if (comments != null && !comments.hasField("confirmedPhotoId")) {
                comments.addField("confirmedPhotoId", String.class);
            }
        }
        if (newVersion >= 37) {
            RealmObjectSchema photos = schema.get("StackPhotoDB");
            if (photos != null && !photos.hasField("gallerySourceHash")) {
                photos.addField("gallerySourceHash", String.class);
            }
        }
        if (newVersion >= 38) {
            RealmObjectSchema log = schema.get("LogDB");
            if (log != null) {
                if (!log.hasField("code_dad2")) {
                    log.addField("code_dad2", String.class);
                }
                if (!log.hasField("additional_data")) {
                    log.addField("additional_data", String.class);
                }
            }
        }
        if (newVersion >= 39) {
            RealmObjectSchema report = schema.get("ReportPrepareDB");
            if (report != null && !report.hasField("pendingPpaAddition")) {
                report.addField("pendingPpaAddition", boolean.class);
            }
        }

    }
}


// EXAMPLE
/*
        // Migrate to VersionApp 1: Add a new class.
        // Example:
        // public Person extends RealmObject {
        //     private String name;
        //     private int age;
        //     // getters and setters left out for brevity
        // }
        if (oldVersion == 0) {
            schema.create("Person")
                    .addField("name", String.class)
                    .addField("age", int.class);
            oldVersion++;
        }

        // Migrate to VersionApp 2: Add a primary key + object references
        // Example:
        // public Person extends RealmObject {
        //     private String name;
        //     private int age;
        //     @PrimaryKey
        //     private int id;
        //     private Dog favoriteDog;
        //     private RealmList<Dog> dogs;
        //     // getters and setters left out for brevity
        // }
        if (oldVersion == 1) {
            schema.get("Person")
                    .addField("id", long.class, FieldAttribute.PRIMARY_KEY)
                    .addRealmObjectField("favoriteDog", schema.get("Dog"))
                    .addRealmListField("dogs", schema.get("Dog"));
            oldVersion++;
        }
*/
