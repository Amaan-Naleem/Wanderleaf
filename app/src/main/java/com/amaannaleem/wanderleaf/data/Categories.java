package com.amaannaleem.wanderleaf.data;

import com.amaannaleem.wanderleaf.App;
import com.amaannaleem.wanderleaf.R;

import java.util.ArrayList;
import java.util.List;

/** Place categories: seven built in, plus the ones an admin adds. */
public final class Categories {
    public static final String[][] BASE = {
            {"Hotels", "tourism=hotel|hostel|guest_house|motel|apartment"},
            {"Food", "amenity=restaurant|cafe|fast_food"},
            {"Attractions", "tourism=attraction|museum|viewpoint|zoo|gallery|theme_park"},
            {"Mountains", "natural=peak|volcano"},
            {"ATMs", "amenity=atm|bank"},
            {"Fuel", "amenity=fuel"},
            {"Hospitals", "amenity=hospital|clinic|pharmacy"}};

    private Categories() {
    }

    /** Each entry is {name, map tag}. An admin can hide a built-in category. */
    public static List<String[]> all() {
        List<String[]> out = new ArrayList<>();
        List<Doc> custom = Db.get(App.context()).kind("category");
        for (String[] b : BASE) if (!hidden(b[0])) out.add(b);
        for (Doc d : custom) if (!d.bool("hidden")) out.add(new String[]{d.str("name"), d.str("tag")});
        return out;
    }

    public static boolean hidden(String name) {
        for (Doc d : Db.get(App.context()).kind("category")) {
            if (d.bool("hidden") && d.str("name").equals(name)) return true;
        }
        return false;
    }

    public static int icon(String name) {
        switch (name) {
            case "Hotels":
                return R.drawable.ic_hotel;
            case "Food":
                return R.drawable.ic_food;
            case "Attractions":
                return R.drawable.ic_camera;
            case "Mountains":
                return R.drawable.ic_activity;
            case "ATMs":
                return R.drawable.ic_atm;
            case "Fuel":
                return R.drawable.ic_fuel;
            case "Hospitals":
                return R.drawable.ic_hospital;
            default:
                return R.drawable.ic_pin;
        }
    }
}
