package nfl;

import nfl.model.Spread;
import nfl.model.WeeklyData;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

class SpreadFetcher {

    private final DateTimeFormatter testDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH);
    private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d yyyy h:mm a", Locale.ENGLISH);
    private final ZoneId newYorkZone = ZoneId.of("America/New_York");
    private final DateTimeFormatter dateTimeFormatterAlternative = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm'Z'", Locale.ENGLISH);
    private final ZoneId zuluZone = ZoneId.of("UTC");
    private final String[] allowedTeams = new String[]{
            "Arizona",
            "Atlanta",
            "Baltimore",
            "Buffalo",
            "Carolina",
            "Chicago",
            "Cincinnati",
            "Cleveland",
            "Dallas",
            "Denver",
            "Detroit",
            "Green Bay",
            "Houston",
            "Indianapolis",
            "Jacksonville",
            "Kansas City",
            "Las Vegas",
            "Los Angeles Chargers",
            "Los Angeles Rams",
            "Miami",
            "Minnesota",
            "New England",
            "New Orleans",
            "New York Giants",
            "New York Jets",
            "Philadelphia",
            "Pittsburgh",
            "San Francisco",
            "Seattle",
            "Tampa Bay",
            "Tennessee",
            "Washington"};


    WeeklyData fetch(String header) throws IOException, ParseException {
        return fetchSpreadsFromConfiguredUrl(header);
    }

    private WeeklyData fetchSpreadsFromConfiguredUrl(String header) throws IOException {
        Properties appProps = new Properties();
        appProps.load(Files.newInputStream(Paths.get("app.properties")));

        final String url = appProps.getProperty("spreadsSource");
        // String gameDate = "";
        // SimpleDateFormat formatter = new SimpleDateFormat("y MMMM d h:mmaa z", Locale.ENGLISH);
        // formatter.setTimeZone(TimeZone.getTimeZone("America/New_York"));

        WebDriver driver = new ChromeDriver();
        driver.get(url);
        String html = driver.getPageSource();
        Document doc = Jsoup.parse(html);
        driver.quit();

        Elements spreadsByWeek = doc.select("[data-testid=\"prism-LayoutCard\"]");
        System.out.println("Found " + spreadsByWeek.size() + " week containers");

        Element relevantWeek = null;
        for (Element weekElement : spreadsByWeek) {
            if (isRelevantWeek(weekElement, header)) {
                relevantWeek = weekElement;
                break;
            }
        }
        if (relevantWeek == null) {
            System.out.println("Could not find " + header);
            throw new RuntimeException("Could not find header");
        }

        System.out.println("Section check1 " + relevantWeek.children().size());
        System.out.println("Section check2 " + relevantWeek.children().get(0).children().size());
        System.out.println("Section check3 " + relevantWeek.children().get(1).children().size());
        System.out.println("Section check4 " + relevantWeek.children().get(1).children().get(0).children().size());

        Elements detailSections = relevantWeek.children().get(1).children().get(0).children();
        System.out.println("Sections " + detailSections.size());
        if (detailSections.size() % 2 == 1) {
            throw new RuntimeException("Found unexpected odd number of detail sections");
        }

        return extractSpreadsFromDetailSections(detailSections);
    }

    private boolean isRelevantWeek(Element element, String header) {
        Elements children = element.children();
        for (Element child : children) {
            if (child.text().contains(header)) {
                return true;
            }
        }
        return false;
    }

    private WeeklyData extractSpreadsFromDetailSections(Elements detailSections) {
        WeeklyData data = new WeeklyData();
        List<Spread> rawSpreads = new ArrayList<>();

        List<String> byeWeekTeams = new ArrayList<>();
        for (String team : allowedTeams) {
            byeWeekTeams.add(team.replace("Los Angeles", "LA").replace("New York", "NY"));
        }

        int numberOfGameDays = detailSections.size() / 2;

        System.out.println("Number of game days " + numberOfGameDays);

        for (int day = 0; day < numberOfGameDays; day++) {
            rawSpreads.addAll(getSpreadsByDay(detailSections.get(2 * day),  detailSections.get(2 * day + 1)));
        }

        data.setSpreads(rawSpreads);

        for (Spread spread : rawSpreads) {
            byeWeekTeams.remove(spread.getFavorite().replace("At ", ""));
            byeWeekTeams.remove(spread.getUnderdog().replace("At ", ""));
        }
        data.setByeWeekTeams(byeWeekTeams);
        return data;
    }

    private List<Spread> getSpreadsByDay(Element date, Element games) {
        try {
            testDateFormatter.parse(date.text());
            System.out.println(" date " + testDateFormatter.parse(date.text()));
        } catch (Exception ex) {
            System.out.println("Failed to parse date " + date.text());
            throw new RuntimeException(ex);
        }

        List<Spread> spreads = new ArrayList<>();
        System.out.println("Number of games " + games.children().size());
        for (Element game : games.children()) {
            System.out.println("Text1 " + game.text());
            System.out.println("Checking1 " + game.children().get(1).children().size());
            System.out.println("Text2 " + game.children().get(1).text());
            System.out.println("Checking2 " + game.children().get(1).children().get(0).children().size());
            System.out.println("Checking3 " + game.children().get(1).children().get(0).children().get(0).children().size());
            System.out.println("Checking4 " + game.children().get(1).children().get(0).children().get(0).children().get(0).children().size());
            Elements children = game.children().get(1).children().get(0).children().get(0).children().get(0).children();
            String dateText = date.text() + " 2026 " + children.get(0).text();
            System.out.println("dateText: " + dateText);
            LocalDateTime ldt = LocalDateTime.parse(dateText, dateTimeFormatter);
            Date dateTime = Date.from(ldt.atZone(ZoneId.of("Europe/Berlin")).toInstant());

            // System.out.println("LocalDateTime: " + children.get(0).text());
            // LocalDateTime ldt = LocalDateTime.parse(children.get(0).text(), dateTimeFormatterAlternative);
            // Date dateTime = Date.from(ldt.atZone(zuluZone).toInstant());

            Spread spread = new Spread();
            spread.setDateTime(dateTime);

            setTeamsAndSpreadValue(spread, children);
            spreads.add(spread);
        }
        return spreads;
    }

    private void setTeamsAndSpreadValue(Spread spread, Elements elements) {
        String firstTeam = elements.get(5).text();
        System.out.println("First team full string: " + firstTeam);
        String secondTeam = elements.get(10).text();
        System.out.println("Second team full string: " + secondTeam);

        String spreadString = elements.get(7).text().split(" ")[0];
        System.out.println("Value text: " + spreadString);


        List<String> evenValues = List.of("Ev", "-", "--", "OFF", "0.0");
        double spreadValue = evenValues.contains(spreadString) ? 0.5 : Double.parseDouble(spreadString);
        if ((spreadValue % 1 == 0) && (spreadValue != 0)) {
            spreadValue -= 0.5;
        }

        for (String team : allowedTeams) {
            if (firstTeam.contains(team)) {
                firstTeam = (firstTeam.contains("Home") ? "At " : "")
                        + team.replace("Los Angeles", "LA").replace("New York", "NY");
            } else if (secondTeam.contains(team)) {
                secondTeam = (secondTeam.contains("Home") ? "At " : "")
                        + team.replace("Los Angeles", "LA").replace("New York", "NY");
            }
        }

        if (spreadValue > 0) {
            spread.setFavorite(secondTeam);
            spread.setUnderdog(firstTeam);
            spread.setSpread(spreadValue);
        } else {
            spread.setFavorite(firstTeam);
            spread.setUnderdog(secondTeam);
            spread.setSpread(-1 * spreadValue);
        }
    }
}
