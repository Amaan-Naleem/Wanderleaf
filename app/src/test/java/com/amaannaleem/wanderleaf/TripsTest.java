package com.amaannaleem.wanderleaf;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.TravelApi;
import com.amaannaleem.wanderleaf.data.Trips;

import org.json.JSONArray;
import org.junit.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Run with: gradlew testDebugUnitTest */
public class TripsTest {
    private static Doc expense(String payer, double amount, String... split) {
        return new Doc("expense").set("payer", payer).set("amount", amount).set("split", new JSONArray(Arrays.asList(split)));
    }

    private static Doc trip(int from, int to) {
        LocalDate now = LocalDate.now();
        return new Doc("trip").set("start", now.plusDays(from).toString()).set("end", now.plusDays(to).toString());
    }

    @Test
    public void oneBillIsSharedEqually() {
        List<Object[]> pay = Trips.settle(Arrays.asList(expense("Amaan", 100, "Amaan", "Friend")));
        assertEquals(1, pay.size());
        assertEquals("Friend", pay.get(0)[0]);
        assertEquals("Amaan", pay.get(0)[1]);
        assertEquals(50, (double) pay.get(0)[2], 0.001);
    }

    @Test
    public void nobodyOwesAnythingWithoutBills() {
        assertTrue(Trips.settle(new ArrayList<>()).isEmpty());
    }

    @Test
    public void randomBillsAlwaysSettleToZero() {
        Random r = new Random(1);
        String[] people = {"A", "B", "C", "D", "E"};
        for (int round = 0; round < 500; round++) {
            List<Doc> bills = new ArrayList<>();
            Map<String, Double> balance = new HashMap<>();
            for (int i = 0; i < 8; i++) {
                List<String> split = new ArrayList<>();
                for (String p : people) if (r.nextBoolean()) split.add(p);
                if (split.isEmpty()) split.add("A");
                double amount = r.nextInt(100000) / 100.0;
                String payer = people[r.nextInt(people.length)];
                bills.add(expense(payer, amount, split.toArray(new String[0])));
                balance.merge(payer, amount, Double::sum);
                for (String p : split) balance.merge(p, -amount / split.size(), Double::sum);
            }
            List<Object[]> pay = Trips.settle(bills);
            assertTrue(pay.size() < people.length);
            for (Object[] p : pay) {
                balance.merge((String) p[0], (double) p[2], Double::sum);
                balance.merge((String) p[1], -(double) p[2], Double::sum);
            }
            for (double left : balance.values()) assertEquals(0, left, 0.05);
        }
    }

    @Test
    public void tripStatusFollowsTheDates() {
        assertEquals("Day 1 of 4", Trips.status(trip(0, 3)));
        assertEquals("Starts tomorrow", Trips.status(trip(1, 3)));
        assertEquals("In 5 days", Trips.status(trip(5, 8)));
        assertEquals("Finished", Trips.status(trip(-5, -1)));
        assertEquals(0, Trips.when(trip(-2, 0)));
    }

    @Test
    public void moneyIsEasyToRead() {
        assertEquals("Rs 1,234.50", Trips.money(1234.5, "LKR"));
        assertEquals("USD 2,000", Trips.money(2000, "USD"));
        assertEquals("-Rs 50", Trips.money(-50, "LKR"));
    }

    @Test
    public void distanceFromGalleToColombo() {
        double m = TravelApi.meters(6.0329, 80.2168, 6.9271, 79.8612);
        assertEquals(107_000, m, 2_000);
        assertEquals("850 m", TravelApi.distance(850));
    }
}
