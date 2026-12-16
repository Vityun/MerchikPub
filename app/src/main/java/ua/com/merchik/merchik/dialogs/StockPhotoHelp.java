package ua.com.merchik.merchik.dialogs;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.Toast;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import kotlin.Unit;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.Options.Buttons.OptionButtonPhotoFOT;
import ua.com.merchik.merchik.data.Database.Room.AddressSDB;
import ua.com.merchik.merchik.data.Database.Room.TradeMarkSDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.database.realm.tables.OptionsRealm;
import ua.com.merchik.merchik.database.realm.tables.WpDataRealm;
import ua.com.merchik.merchik.database.room.RoomManager;
import ua.com.merchik.merchik.dialogs.features.MessageDialogBuilder;
import ua.com.merchik.merchik.dialogs.features.dialogMessage.DialogStatus;

public final class StockPhotoHelp {
    private static final String WORD = "ЗАЛИШКАМИ";
    private static final String QUESTION = "Де отримати фото із ЗАЛИШКАМИ?";
    private static final Pattern PACKAGE_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");
    private static final String RESOURCE_LINK = "app://network-application";
    private static final String SAMPLE_LINK = "app://stock-photo-sample";

    private StockPhotoHelp() {}

    public static boolean isButtonWithoutControl(String optionId, String controlId) {
        return "135158".equals(optionId) && (controlId == null || controlId.isEmpty() || "0".equals(controlId));
    }

    public static SpannableStringBuilder withLink(CharSequence source, int bodyStart,
                                                   boolean inlineWord, long visitId) {
        SpannableStringBuilder text = new SpannableStringBuilder(source);
        int start = inlineWord ? source.toString().indexOf(WORD, bodyStart) : -1;
        int end;
        if (start >= 0) {
            end = start + WORD.length();
        } else {
            text.append("\n\n");
            start = text.length();
            text.append(QUESTION);
            end = text.length();
        }
        text.setSpan(new ClickableSpan() {
            @Override public void onClick(View widget) {
                show(Globals.unwrap(widget.getContext()), visitId);
            }
        }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    public static void show(Activity activity, long visitId) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        MessageDialogBuilder dialog = new MessageDialogBuilder(activity)
                .setTitle("Як отримати фото залишків")
                .setStatus(DialogStatus.INFO);
        WpDataDB visit = visitId < 0 ? null : WpDataRealm.getWpDataRowById(visitId);
        TradeMarkSDB network = visit == null ? null : networkForAddress(visit.getAddr_id());
        String application = applicationValue(network);
        if (application == null) {
            dialog.setMessage(generalInstruction());
        } else {
            long dad2 = visit.getCode_dad2();
            String name = network.nm == null || network.nm.trim().isEmpty() ? ""
                    : " «" + htmlText(network.nm.trim()) + "»";
            dialog.setMessage(networkInstruction(name)).setOnMessageLinkClick(link -> {
                if (RESOURCE_LINK.equals(link)) {
                    confirmResource(activity, application, name);
                } else if (SAMPLE_LINK.equals(link)) {
                    OptionButtonPhotoFOT.openSamples(activity, visitId, network.id,
                            OptionsRealm.getOption(String.valueOf(dad2), "135158"));
                }
                return Unit.INSTANCE;
            });
        }
        dialog.show();
    }

    static String generalInstruction() {
        return "Для того, чтобы изготовить Фото остатков товара (ФОТ) уточните у сотрудника магазина (ПТТ) "
                + "или у своего супервайзера, каким образом в данной ТТ предоставляются данные об остатках товаров. "
                + "Это может быть Приложение, Сайт, или компьютер (ПК) самой ТТ (\"сканер\", \"ай-кипер\", \"жираф\" и т.д.). "
                + "Получив эти данные, сделайте фото (или скрин экрана) на котором отображен сам товар и его остатки."
                + "<br><br>Якщо у вас є посилання на сайт або застосунок мережі, передайте його своєму керівнику.";
    }

    static String networkInstruction(String nameSuffix) {
        return "Для того, чтобы получить данные о фактических остатках товаров, перейдите по "
                + "<a href=\"" + RESOURCE_LINK + "\">ССЫЛКЕ</a> на ресурс сети" + nameSuffix
                + ", установите необходимые фильтры (адрес, товар и т.д.) и найдите указанные товары. "
                + "После этого по каждому товару снимите скрин с данными о его остатках в соответствии с этим "
                + "<a href=\"" + SAMPLE_LINK + "\">ОБРАЗЦОМ</a>.";
    }

    private static String htmlText(String value) {
        // Literal braces would select the visit-markup parser instead of HTML in MessageDialog.
        return TextUtils.htmlEncode(value).replace("{", "&#123;").replace("}", "&#125;");
    }

    private static void confirmResource(Activity activity, String application, String nameSuffix) {
        new MessageDialogBuilder(activity)
                .setTitle("Открыть ресурс сети?")
                .setStatus(DialogStatus.INFO)
                .setMessage("Открыть ресурс: " + htmlText(application) + " сети" + nameSuffix
                        + " для получения данных об остатках товаров?")
                .setOnCancelAction(activity.getString(R.string.no), () -> Unit.INSTANCE)
                .setOnConfirmAction(activity.getString(R.string.yes), () -> {
                    openResource(activity, application);
                    return Unit.INSTANCE;
                }).show();
    }

    public static void openResource(Context context, String application) {
        boolean opened = openApplication(application,
                pkg -> start(context, context.getPackageManager().getLaunchIntentForPackage(pkg)),
                url -> {
                    Uri uri = Uri.parse(url).normalizeScheme();
                    Intent view = new Intent(Intent.ACTION_VIEW, uri);
                    if ("market".equals(uri.getScheme())) view.setPackage("com.android.vending");
                    return start(context, view);
                });
        if (!opened) {
            Toast.makeText(context, "Не вдалося відкрити посилання на застосунок мережі.",
                    Toast.LENGTH_LONG).show();
        }
    }

    public static String applicationForAddress(int addressId) {
        return applicationValue(networkForAddress(addressId));
    }

    static String applicationValue(TradeMarkSDB network) {
        if (network == null) return null;
        String value = network.application == null ? "" : network.application.trim();
        // Some directory rows still contain a test placeholder or the iOS listing.
        if (!value.isEmpty() && !"test".equalsIgnoreCase(value)
                && !value.toLowerCase(Locale.ROOT).startsWith("https://apps.apple.com/")) {
            return value;
        }

        String name = network.nm == null ? "" : network.nm.trim().toLowerCase(Locale.ROOT);
        if ("522".equals(network.id) || "варус".equals(name) || "varus".equals(name)) return "com.omega.dt";
        if ("320".equals(network.id) || "метро".equals(name) || "metro".equals(name)) {
            return "de.metro.alex.customer.digitalcard.metro";
        }
        if ("1012".equals(network.id) || "ева".equals(name) || "eva".equals(name)) return "com.rush.eva";
        if ("351".equals(network.id) || "7752".equals(network.id)
                || "епіцентр".equals(name) || "эпицентр".equals(name)) return "ua.epicentrk";

        // TODO: привязать «Нова лінія» и «Фоззі» по tp_id, когда подтвердим их ID в trade_mark.
        if ("нова лінія".equals(name) || "новая линия".equals(name)) return "https://www.nl.ua/";
        if ("фоззі".equals(name) || "фоззи".equals(name) || "fozzy".equals(name)) return "ua.fozzy.android";
        return null;
    }

    private static TradeMarkSDB networkForAddress(int addressId) {
        if (addressId <= 0 || RoomManager.SQL_DB == null) return null;
        try {
            AddressSDB address = RoomManager.SQL_DB.addressDao().getById(addressId);
            if (address == null || address.tpId == null || address.tpId <= 0) return null;
            return RoomManager.SQL_DB.tradeMarkDao().getById(address.tpId.toString());
        } catch (RuntimeException e) {
            Globals.writeToMLOG("ERROR", "StockPhotoHelp", "addressId=" + addressId + ": " + e.getClass().getSimpleName());
            return null;
        }
    }

    private static boolean start(Context context, Intent intent) {
        if (intent == null) return false;
        try {
            context.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    static boolean openApplication(String raw, Predicate<String> launchPackage, Predicate<String> openUrl) {
        if (raw == null) return false;
        String value = raw.trim();
        if (PACKAGE_NAME.matcher(value).matches()) {
            return launchPackage.test(value) || openPlay("details?id=" + value, openUrl);
        }
        try {
            if (value.matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} _-]*")) {
                // A display name is not a package ID; do not invent a listing for it.
                String query = new URI(null, null, value, null).toASCIIString();
                return openPlay("search?q=" + query + "&c=apps", openUrl);
            }
            URI uri = new URI(value);
            if (uri.getHost() == null || uri.getRawUserInfo() != null) return false;
            if ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) {
                if ("play.google.com".equalsIgnoreCase(uri.getHost())
                        && "/store/apps/details".equals(uri.getRawPath()) && uri.getRawQuery() != null) {
                    for (String param : uri.getRawQuery().split("&")) {
                        if (param.startsWith("id=") && PACKAGE_NAME.matcher(param.substring(3)).matches()) {
                            return launchPackage.test(param.substring(3)) || openPlay("details?" + uri.getRawQuery(), openUrl);
                        }
                    }
                }
                return openUrl.test(uri.toASCIIString());
            }
            if ("market".equalsIgnoreCase(uri.getScheme()) && "details".equalsIgnoreCase(uri.getRawAuthority())
                    && uri.getRawPath().isEmpty() && uri.getRawQuery() != null && uri.getRawQuery().startsWith("id=")
                    && PACKAGE_NAME.matcher(uri.getRawQuery().substring(3).split("&", 2)[0]).matches()) {
                return openPlay("details?" + uri.getRawQuery(), openUrl);
            }
        } catch (URISyntaxException ignored) {
            // Do not pass arbitrary schemes or malformed values from the directory to Android.
        }
        return false;
    }

    private static boolean openPlay(String path, Predicate<String> openUrl) {
        String webPath = path.startsWith("details?") ? "apps/" + path : path;
        return openUrl.test("market://" + path) || openUrl.test("https://play.google.com/store/" + webPath);
    }
}
