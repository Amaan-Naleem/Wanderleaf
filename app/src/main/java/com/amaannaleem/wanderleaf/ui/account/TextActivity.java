package com.amaannaleem.wanderleaf.ui.account;

import com.amaannaleem.wanderleaf.R;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;

/** Privacy policy and terms. */
public class TextActivity extends ScreenActivity {
    private static final String[][] PRIVACY = {
            {"What we store", "Your name, email, trips, budgets, journal, saved places and reviews. Travel documents stay on your phone."},
            {"Where it is stored", "On your phone. When online accounts are switched on, trips, trip photos, chat messages and reviews are also stored in Google Firebase so they can sync. People in a trip can see its plan, spending, photos and chat."},
            {"Your documents", "Tickets, passport and visa copies are encrypted on your phone. They are never uploaded and are not part of backups."},
            {"Your location", "It is used to show places near you, and it is sent to the map services listed below for that. It is shared with your trip only when you turn on live sharing, and only for the time you choose."},
            {"Services we use", "OpenStreetMap (Overpass, Nominatim and map tiles), OSRM for routes, Open-Meteo for weather, ExchangeRate-API for currency, Google ML Kit for translation, Wikimedia for place photos, Firebase Crashlytics for crash reports, and Google Gemini only if you add a key. They receive only what they need, such as a place name or map position."},
            {"Your choices", "You can edit or delete anything in the app. Delete account, in Settings, removes your trips, reviews and profile."},
            {"Contact", "Questions about your data? Use Help and support in the app."}};
    private static final String[][] TERMS = {
            {"Using the app", "Wanderleaf helps you plan trips. Please use it lawfully and respect other travellers."},
            {"Check before you go", "Opening hours, routes, prices, weather, exchange rates and suggested plans can be wrong or out of date. Check important details yourself."},
            {"Emergencies", "The SOS screen opens your phone's call and message apps. It does not contact emergency services for you and may not work without a signal."},
            {"Bookings", "Hotels and flights are booked on other websites under their own terms."},
            {"Reviews", "Write honestly and politely. Reviews that insult people or break the law can be removed."},
            {"Your account", "Keep your password and PIN safe. Accounts that harm others can be turned off."}};

    @Override
    protected int sceneType() {
        return Scenery.HILLS;
    }

    @Override
    protected void build() {
        boolean privacy = "privacy".equals(getIntent().getStringExtra("page"));
        head(privacy ? "Privacy policy" : "Terms of use", "");
        for (String[] p : privacy ? PRIVACY : TERMS) {
            k.wide(k.label(p[0], 18, R.color.ink, R.font.display), 18);
            k.text(p[1]);
        }
    }
}
