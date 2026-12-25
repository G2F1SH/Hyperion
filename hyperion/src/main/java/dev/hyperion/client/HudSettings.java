package dev.hyperion.client;

import java.util.*;
import dev.hyperion.client.PanelScreen.Item;

final class HudSettings {
    static final int TAB=8;
    static final Map<String,Object> defaults=Map.ofEntries(
        Map.entry("fps",true),Map.entry("effects",true),Map.entry("coordinates",false),
        Map.entry("facing",false),Map.entry("speed",false),Map.entry("ping",false),
        Map.entry("detailed",true),Map.entry("hud_right",false),Map.entry("hud_scale",100),
        Map.entry("hud_opacity",70),Map.entry("durability",false),Map.entry("vitals",false),
        Map.entry("clock",false),Map.entry("sunset",false),Map.entry("biome",false),Map.entry("jade_style",true));
    static final List<Item> items=List.of(
        new Item("fps",TAB,"@option.fps","@option.fps.hint"),
        new Item("effects",Tools.SURVIVAL,"@option.effects","@option.effects.hint"),
        new Item("coordinates",TAB,"@option.coordinates","@option.coordinates.hint"),
        new Item("facing",TAB,"@option.facing","@option.facing.hint"),
        new Item("speed",TAB,"@option.speed","@option.speed.hint"),
        new Item("ping",TAB,"@option.ping","@option.ping.hint"),
        new Item("detailed",Tools.SURVIVAL,"@option.detailed","@option.detailed.hint"),
        new Item("hud_right",TAB,"@option.hud_right","@option.hud_right.hint"),
        new Item("hud_scale",TAB,"@option.hud_scale","@option.hud_scale.hint",65,150),
        new Item("hud_opacity",TAB,"@option.hud_opacity","@option.hud_opacity.hint",0,100),
        new Item("durability",Tools.SURVIVAL,"@option.durability","@option.durability.hint"),
        new Item("vitals",Tools.SURVIVAL,"@option.vitals","@option.vitals.hint"),
        new Item("clock",TAB,"@option.clock","@option.clock.hint"),
        new Item("sunset",TAB,"@option.sunset","@option.sunset.hint"),
        new Item("biome",TAB,"@option.biome","@option.biome.hint"),
        new Item("jade_style",TAB,"@option.jade_style","@option.jade_style.hint"));
    static final String[] icons={"gauge","potion","pin","compass","speedometer","signal","timer","align",
        "size","opacity","pick","heart","clock","sunset","biome","cube"};
}
