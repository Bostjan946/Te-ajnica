import org.w3c.dom.*;
import javax.xml.parsers.*;

import java.io.BufferedInputStream;
import java.net.URL;
import java.time.LocalDate;
import java.util.*;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.awt.geom.AffineTransform;

public class Main {

    // Simple container for one exchange-rate entry on one date.
    static class Rate {
        LocalDate date;
        double value;

        Rate(LocalDate date, double value) {
            this.date = date;
            this.value = value;
        }
    }

    // Main program entry point.
    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);    // Tool for reading user input from the console.

        // Read the two currencies the user wants to compare.
        System.out.print("Valuta 1 (npr. USD): ");
        String currency1 = sc.nextLine().toUpperCase();

        System.out.print("Valuta 2 (npr. CHF): ");
        String currency2 = sc.nextLine().toUpperCase();

        // Read the date range for which the user wants to see the rates.
        System.out.print("Datum od (YYYY-MM-DD): ");
        LocalDate from = LocalDate.parse(sc.nextLine());

        System.out.print("Datum do (YYYY-MM-DD): ");
        LocalDate to = LocalDate.parse(sc.nextLine());

        // Load exchange rates for both currencies from the BSI XML feed.
        Map<String, List<Rate>> data = loadRates(currency1, currency2);

        System.out.println("\nTEČAJNICA\n");

        // Print the rates that fall inside the requested date range.
        List<Rate> list1 = data.get(currency1);
        List<Rate> list2 = data.get(currency2);

        // Print the header of the table.
        System.out.printf("%s      | %s | %s%n", "Datum", currency1, currency2);
        for (int i = 0; i < list1.size(); i++) {

            Rate r1 = list1.get(i);
            Rate r2 = list2.get(i);

            // Print the row only if the date is within the specified range.
            if (!r1.date.isBefore(from) && !r1.date.isAfter(to)) {
                
                System.out.printf(
                        "%s | %.4f | %.4f%n",
                        r1.date,
                        r1.value,
                        r2.value
                );
            }
        }

        // Filter the rates to only include those within the specified date range, for graphing and further analysis.
        List<Rate> filtered1 = list1.stream()
            .filter(r -> !r.date.isBefore(from) && !r.date.isAfter(to))
            .toList();
        List<Rate> filtered2 = list2.stream()
            .filter(r -> !r.date.isBefore(from) && !r.date.isAfter(to))
            .toList();

        SimpleGraph.showGraph(currency1, filtered1);    // Show the graph for the first currency.
        SimpleGraph.showGraph(currency2, filtered2);    // Show the graph for the second currency.

        if (!filtered1.isEmpty() && !filtered2.isEmpty()) {

            Rate start1 = filtered1.get(0);
            Rate start2 = filtered2.get(0);
            Rate end1 = filtered1.get(filtered1.size() - 1);
            Rate end2 = filtered2.get(filtered2.size() - 1);

            // Show the user the initial and final rates, and ask for an amount to perform a circular conversion.
            System.out.printf(
                "%nZačetni datum: %s, končni datum: %s%n",
                start1.date,
                end1.date
            );
            System.out.printf(
                "Začetni tečaji: %s = %.4f, %s = %.4f%n",
                currency1, start1.value,
                currency2, start2.value
            );
            System.out.printf(
                "Končni tečaji: %s = %.4f, %s = %.4f%n",
                currency1, end1.value,
                currency2, end2.value
            );
            System.out.println("\nVnesite znesek za krožni prenos (npr. 100): ");
            double amount = sc.nextDouble();

            // Perform the circular conversion: currency1 -> currency2 -> currency1, and calculate the percentage difference.
            double convertedToCurrency2 = amount / start1.value * start2.value;
            double convertedBackToCurrency1 = convertedToCurrency2 / end2.value * end1.value;
            double difference = convertedBackToCurrency1 - amount;
            double percent = (difference / amount) * 100.0;

            // Show the results of the circular conversion and the percentage difference.
            System.out.printf(
                "Ob zacetku bi %,.2f %s pretvorili v %,.2f %s, ob koncu pa nazaj v %,.2f %s%n (%.2f%%)",
                amount, currency1,
                convertedToCurrency2, currency2,
                convertedBackToCurrency1, currency1,
                percent
            );
        }

        sc.close();     // Close the scanner to free up resources.
    }

    // Method to load exchange rates for the specified currencies from the BSI XML feed.
    static Map<String, List<Rate>> loadRates(String c1, String c2) throws Exception {

        // BSI publishes the exchange rates as an XML document.
        String url =
                "https://www.bsi.si/_data/tecajnice/dtecbs-l.xml";

        // Prepare an XML parser and read the remote document.
        DocumentBuilderFactory factory =
                DocumentBuilderFactory.newInstance();

        DocumentBuilder builder =
                factory.newDocumentBuilder();

        Document doc = builder.parse(
                new BufferedInputStream(
                        new URL(url).openStream()
                )
        );

        // Each row in the XML document corresponds to one date, and contains multiple currency entries.
        NodeList rows = doc.getElementsByTagName("tecajnica");

        // Store only the currencies requested by the user.
        Map<String, List<Rate>> result = new HashMap<>();

        result.put(c1, new ArrayList<>());
        result.put(c2, new ArrayList<>());

        // Iterate through all rows and extract the rates for the requested currencies.
        for (int i = 0; i < rows.getLength(); i++) {

            Element row = (Element) rows.item(i);

            String dateStr = row.getAttribute("datum");     // The date is stored as an attribute of the row element.
            LocalDate date = LocalDate.parse(dateStr);

            // Each row contains multiple currency entries for the same date.
            NodeList currencies = row.getElementsByTagName("tecaj");

            // Iterate through the currency entries and extract the rates for the requested currencies.
            for (int j = 0; j < currencies.getLength(); j++) {

                // Each currency entry has an attribute "oznaka" which contains the currency code, and the text content of the element is the exchange rate.
                Element curr = (Element) currencies.item(j);

                // Extract the currency code and the exchange rate, and store it in the result map if it matches one of the requested currencies.
                String code = curr.getAttribute("oznaka");
                String rateStr = curr.getTextContent()
                        .replace(",", ".");

                // Check if the currency code matches one of the requested currencies, and if so, parse the exchange rate and add it to the list of rates for that currency.
                if (code.equals(c1) || code.equals(c2)) {

                    double value = Double.parseDouble(rateStr);

                    result.get(code).add(
                            new Rate(date, value)
                    );
                }
            }
        }

        return result;      // Return the map containing the lists of rates for the requested currencies.
    }

    // SimpleGraph is a custom Swing component that draws a line graph of exchange rates over time for a given currency.
    static class SimpleGraph extends JPanel {

    private final List<Rate> rates;     // List of exchange rates to be plotted on the graph.
    private final String currency;      // The currency code for which the graph is being drawn, used for labeling the graph.

    public SimpleGraph(String currency, List<Rate> rates) {
        this.currency = currency;
        this.rates = rates;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        int n = rates.size();
        if (n == 0) return;

        double max = rates.stream().mapToDouble(r -> r.value).max().orElse(1.0);
        double min = rates.stream().mapToDouble(r -> r.value).min().orElse(0.0);

        int left = 70;
        int right = 20;
        int top = 30;
        int bottom = 60;

        int plotWidth = w - left - right;
        int plotHeight = h - top - bottom;

        int originX = left;
        int originY = h - bottom;

        // Draw the axes of the graph.
        g2.setColor(Color.DARK_GRAY);
        g2.drawLine(originX, top, originX, originY);
        g2.drawLine(originX, originY, w - right, originY);

        // Draw the title of the graph, centered at the top.
        String title = "Graf - " + currency;
        Font titleFont = g2.getFont().deriveFont(Font.BOLD, 16f);
        g2.setFont(titleFont);
        FontMetrics titleMetrics = g2.getFontMetrics();
        g2.drawString(title, (w - titleMetrics.stringWidth(title)) / 2, top - 6);

        g2.setFont(g2.getFont().deriveFont(12f));
        FontMetrics fm = g2.getFontMetrics();

        String yMinLabel = String.format("%.4f", min);
        String yMaxLabel = String.format("%.4f", max);
        // g2.drawString(yMaxLabel, originX - fm.stringWidth(yMaxLabel) - 8, top + fm.getAscent() / 2);
        // g2.drawString(yMinLabel, originX - fm.stringWidth(yMinLabel) - 8, originY + fm.getAscent() / 2);

        // Draw the x-axis labels, rotating them by 45 degrees for better readability, and only show a maximum of 8 labels to avoid cluttering.
        int xLabelCount = Math.min(n, 8);
        for (int i = 0; i < xLabelCount; i++) {
            int index = xLabelCount == 1 ? 0 : (int) Math.round((double) i * (n - 1) / (xLabelCount - 1));
            int x = originX + (n == 1 ? plotWidth / 2 : (index * plotWidth) / (n - 1));
            String label = rates.get(index).date.toString();
            int labelWidth = fm.stringWidth(label);
            g2.drawLine(x, originY, x, originY + 5);
            AffineTransform oldTransform = g2.getTransform();
            g2.rotate(-Math.PI / 4, x, originY + 10);
            g2.drawString(label, x - labelWidth / 2, originY + fm.getHeight() + 5);
            g2.setTransform(oldTransform);
        }

        // Draw the y-axis labels, showing a maximum of 5 labels evenly spaced between the minimum and maximum values.
        int yTickCount = 5;
        for (int i = 0; i <= yTickCount; i++) {
            double t = (double) i / yTickCount;
            int y = originY - (int) Math.round(t * plotHeight);
            double value = min + t * (max - min);
            String label = String.format("%.4f", value);
            int labelWidth = fm.stringWidth(label);
            g2.drawLine(originX - 5, y, originX, y);
            g2.drawString(label, originX - labelWidth - 8, y + fm.getAscent() / 2 - 2);
        }

        g2.setColor(new Color(31, 119, 180));

        // If there is only one data point, draw it as a single dot in the middle of the graph.
        if (n == 1) {
            int y = valueToY(rates.get(0).value, min, max, originY, plotHeight);
            g2.fillOval(originX - 3, y - 3, 6, 6);
            return;
        }

        // Draw the line graph by connecting the data points with lines, and also draw a small circle at each data point for better visibility.
        for (int i = 0; i < n - 1; i++) {

            int x1 = originX + (i * plotWidth) / (n - 1);
            int x2 = originX + ((i + 1) * plotWidth) / (n - 1);

            int y1 = valueToY(rates.get(i).value, min, max, originY, plotHeight);
            int y2 = valueToY(rates.get(i + 1).value, min, max, originY, plotHeight);

            g2.drawLine(x1, y1, x2, y2);
            g2.fillOval(x1 - 3, y1 - 3, 6, 6);

            if (i == n - 2) {
                g2.fillOval(x2 - 3, y2 - 3, 6, 6);
            }
        }
    }

    // Helper method to convert an exchange rate value to a y-coordinate on the graph, based on the minimum and maximum values and the dimensions of the plotting area.
    private static int valueToY(double value, double min, double max, int originY, int plotHeight) {
        if (max == min) {
            return originY - plotHeight / 2;
        }

        double normalized = (value - min) / (max - min);
        return originY - (int) Math.round(normalized * plotHeight);
    }

    // Static method to create and show a JFrame containing the SimpleGraph component for the specified currency and list of rates.
    public static void showGraph(String currency, List<Rate> rates) {

        JFrame frame = new JFrame("Graf - " + currency);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(800, 600);

        frame.add(new SimpleGraph(currency, rates));

        frame.setVisible(true);
    }
}}