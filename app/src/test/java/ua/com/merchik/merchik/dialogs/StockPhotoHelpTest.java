package ua.com.merchik.merchik.dialogs;

import org.junit.Test;
import ua.com.merchik.merchik.data.Database.Room.TradeMarkSDB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class StockPhotoHelpTest {
    private static final String SILPO = "ua.silpo.android";
    private static final String MARKET = "market://details?id=" + SILPO;
    private static final String WEB = "https://play.google.com/store/apps/details?id=" + SILPO;

    @Test public void networkWithoutFallbackRequiresAConfiguredResource() {
        TradeMarkSDB network = new TradeMarkSDB();
        network.nm = "Сільпо";
        assertNull(StockPhotoHelp.applicationValue(null));
        assertNull(StockPhotoHelp.applicationValue(network));
        network.application = "   ";
        assertNull(StockPhotoHelp.applicationValue(network));
        for (String value : Arrays.asList(SILPO, "https://network.example/app")) {
            network.application = " " + value + " ";
            assertEquals(value, StockPhotoHelp.applicationValue(network));
        }
    }

    @Test public void missingDirectoryResourcesUseTheVisitNetwork() {
        assertEquals("com.omega.dt", resource("522", "Варус", null));
        assertEquals("de.metro.alex.customer.digitalcard.metro", resource("320", "METRO", " "));
        assertEquals("com.rush.eva", resource("1012", null, ""));
        assertEquals("ua.epicentrk", resource("351", "Эпицентр", "https://apps.apple.com/app/id1489179679"));
        assertEquals("ua.epicentrk", resource("7752", "Эпицентр Експрес", ""));
        for (String name : Arrays.asList("Фоззі", "Фоззи", " FOZZY ")) {
            assertEquals("ua.fozzy.android", resource("", name, null));
        }
        for (String name : Arrays.asList("Нова лінія", "Новая линия")) {
            List<String> urls = new ArrayList<>();
            assertTrue(StockPhotoHelp.openApplication(resource("", name, ""), this::unexpectedPackage, urls::add));
            assertEquals(Collections.singletonList("https://www.nl.ua/"), urls);
        }
    }

    @Test public void configuredResourcesWinAndUnrelatedStoresDoNotInheritAnApp() {
        assertEquals("new.network.app", resource("522", "Варус", " new.network.app "));
        assertEquals("https://network.example", resource("351", "Эпицентр", "https://network.example"));
        assertNull(resource("383", "Ашан", "test"));
        assertNull(resource("1643", "Рукавичка", " "));
        assertNull(resource("", "Новая Почта", ""));
        assertNull(resource("", "Фоззі Тест", null));
    }

    @Test public void onlyGeneralInstructionAsksForTheMissingLink() {
        assertTrue(StockPhotoHelp.generalInstruction().contains("<br><br>Якщо у вас є посилання на сайт або застосунок мережі, передайте його своєму керівнику."));
        assertFalse(StockPhotoHelp.networkInstruction(" «Епіцентр»").contains("керівнику"));
    }

    @Test public void networkInstructionsIdentifyTheVisitNetworkAndHaveTwoDistinctLinks() {
        String message = StockPhotoHelp.networkInstruction(" «Сільпо»");
        assertTrue(message.contains("<a href=\"app://network-application\">ССЫЛКЕ</a> на ресурс сети «Сільпо»"));
        assertTrue(message.contains("<a href=\"app://stock-photo-sample\">ОБРАЗЦОМ</a>"));
        assertTrue(StockPhotoHelp.networkInstruction("").contains("на ресурс сети, установите"));
    }

    @Test public void onlyTheStockPhotoButtonWithoutAControlOpensHelpDirectly() {
        for (String absent : Arrays.asList(null, "", "0")) {
            assertTrue(StockPhotoHelp.isButtonWithoutControl("135158", absent));
            assertFalse(StockPhotoHelp.isButtonWithoutControl("138520", absent));
        }
        for (String assigned : Arrays.asList("1470", "158361", "159707", "138341")) {
            assertFalse(StockPhotoHelp.isButtonWithoutControl("135158", assigned));
        }
    }

    @Test public void installedPackageOpensWithoutGoingToPlay() {
        List<String> calls = new ArrayList<>();
        assertTrue(StockPhotoHelp.openApplication(" " + SILPO + " ", calls::add, url -> {
            fail("Unexpected store visit: " + url);
            return false;
        }));
        assertEquals(Collections.singletonList(SILPO), calls);
    }

    @Test public void missingPackageOpensItsListingInPlayOrInTheBrowser() {
        for (boolean hasPlay : new boolean[]{true, false}) {
            List<String> calls = new ArrayList<>();
            assertTrue(StockPhotoHelp.openApplication(SILPO, pkg -> {
                calls.add(pkg);
                return false;
            }, url -> {
                calls.add(url);
                return hasPlay || WEB.equals(url);
            }));
            assertEquals(hasPlay ? Arrays.asList(SILPO, MARKET) : Arrays.asList(SILPO, MARKET, WEB), calls);
        }
        assertFalse(StockPhotoHelp.openApplication(SILPO, pkg -> false, url -> false));
    }

    @Test public void googlePlayListingsTryTheInstalledAppBeforeTheStore() {
        for (String pkg : Arrays.asList("com.omega.dt", "de.metro.alex.customer.digitalcard.metro",
                "com.rush.eva", "ua.fozzy.android", "ua.epicentrk")) {
            String query = "id=" + pkg + "&hl=ru";
            String web = "https://play.google.com/store/apps/details?" + query;
            List<String> calls = new ArrayList<>();
            assertTrue(StockPhotoHelp.openApplication(web, calls::add, calls::add));
            assertEquals(Collections.singletonList(pkg), calls);
            calls.clear();
            assertTrue(StockPhotoHelp.openApplication(web, name -> {
                calls.add(name);
                return false;
            }, url -> { calls.add(url); return url.equals(web); }));
            assertEquals(Arrays.asList(pkg, "market://details?" + query, web), calls);
        }
    }

    @Test public void webLinksOpenDirectlyAndStoreLinksKeepTheirQuery() {
        for (String link : Arrays.asList("https://network.example/app?a=1&b=2", "http://network.example/ua",
                "https://play.google.com.example/store/apps/details?id=ua.epicentrk")) {
            List<String> urls = new ArrayList<>();
            assertTrue(StockPhotoHelp.openApplication(link, this::unexpectedPackage, urls::add));
            assertEquals(Collections.singletonList(link), urls);
        }
        List<String> urls = new ArrayList<>();
        assertTrue(StockPhotoHelp.openApplication(MARKET + "&referrer=visit", this::unexpectedPackage,
                url -> { urls.add(url); return url.startsWith("https:"); }));
        assertEquals(Arrays.asList(MARKET + "&referrer=visit", WEB + "&referrer=visit"), urls);
    }

    private String resource(String id, String name, String application) {
        TradeMarkSDB network = new TradeMarkSDB();
        network.id = id;
        network.nm = name;
        network.application = application;
        return StockPhotoHelp.applicationValue(network);
    }

    @Test public void plainNameSearchesPlayWithoutGuessingAPackage() {
        List<String> urls = new ArrayList<>();
        assertTrue(StockPhotoHelp.openApplication("test", this::unexpectedPackage, urls::add));
        assertEquals(Collections.singletonList("market://search?q=test&c=apps"), urls);
        urls.clear();
        assertTrue(StockPhotoHelp.openApplication("Мій маркет", this::unexpectedPackage,
                url -> { urls.add(url); return url.startsWith("https:"); }));
        String q = "q=%D0%9C%D1%96%D0%B9%20%D0%BC%D0%B0%D1%80%D0%BA%D0%B5%D1%82&c=apps";
        assertEquals(Arrays.asList("market://search?" + q, "https://play.google.com/store/search?" + q), urls);
    }

    @Test public void emptyMalformedAndUnsupportedValuesNeverLaunchAnything() {
        for (String invalid : new String[]{null, "", "  ", "/download", "https:///download",
                "https://name@network.example/app", "javascript:alert(1)", "intent://app", "file:///app.apk",
                "market://details?id=", "market://details?id=test", "market://details?other=app"}) {
            List<String> urls = new ArrayList<>();
            assertFalse(StockPhotoHelp.openApplication(invalid, this::unexpectedPackage, urls::add));
            assertTrue(urls.isEmpty());
        }
    }

    private boolean unexpectedPackage(String pkg) {
        fail("Unexpected package launch: " + pkg);
        return false;
    }
}
