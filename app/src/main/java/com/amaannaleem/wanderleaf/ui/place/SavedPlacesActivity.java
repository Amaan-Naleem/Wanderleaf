package com.amaannaleem.wanderleaf.ui.place;

import com.amaannaleem.wanderleaf.data.Categories;
import com.amaannaleem.wanderleaf.data.Doc;
import com.amaannaleem.wanderleaf.data.Session;
import com.amaannaleem.wanderleaf.ui.kit.Kit;
import com.amaannaleem.wanderleaf.ui.kit.Scenery;
import com.amaannaleem.wanderleaf.ui.kit.ScreenActivity;

import java.util.List;

public class SavedPlacesActivity extends ScreenActivity {
    @Override
    protected int sceneType() {
        return Scenery.LAKE;
    }

    @Override
    protected void build() {
        List<Doc> all = db().owned("saved", Session.uid());
        head("Saved places", all.size() == 1 ? "1 place" : all.size() + " places");
        if (all.isEmpty()) {
            k.empty(Scenery.LAKE, "Nothing saved yet", "Open the Explore tab and save the places you like.", null, null);
            return;
        }
        Kit c = k.card();
        for (Doc p : all) {
            c.item(Categories.icon(p.str("category")), p.str("name"), p.str("category")
                    + (p.str("detail").isEmpty() ? "" : "  ·  " + p.str("detail")), null, () -> PlaceActivity.open(this, p));
        }
    }
}
