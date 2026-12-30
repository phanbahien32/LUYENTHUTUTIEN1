package vn.luyenthu;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class LuyenThu implements ModInitializer {
    public static final String ID = "luyenthu";

    public static final AttachmentType<PetData> PET =
            AttachmentRegistry.createPersistent(id("pet"), PetData.CODEC);

    public static final Item PHU_HA = item("phu_ha");
    public static final Item PHU_TRUNG = item("phu_trung");
    public static final Item PHU_THUONG = item("phu_thuong");
    public static final Item LINH_DAN = item("linh_dan");
    public static final Item DOT_PHA_DAN = item("dot_pha_dan");
    public static final Item LENH_BAI = item("lenh_bai");

    public static Identifier id(String path) { return Identifier.of(ID, path); }

    private static Item item(String name) {
        return Registry.register(Registries.ITEM, id(name), new Item(new Item.Settings()));
    }

    @Override
    public void onInitialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> {
            e.add(PHU_HA);
            e.add(PHU_TRUNG);
            e.add(PHU_THUONG);
            e.add(LINH_DAN);
            e.add(DOT_PHA_DAN);
            e.add(LENH_BAI);
        });
        UseEntityCallback.EVENT.register(PetLogic::use);
        ServerTickEvents.END_WORLD_TICK.register(PetLogic::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(PetLogic::allowDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(PetLogic::afterDeath);
    }
}
