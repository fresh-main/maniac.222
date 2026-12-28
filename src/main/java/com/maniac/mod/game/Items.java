package com.maniac.mod.game;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.component.type.LoreComponent;

import java.util.List;
import java.util.Map;

/** Item factory. Every game item carries custom_data {mid:"..."} and reuses the models from the resource pack. */
public final class Items {
    private Items() {}

    public record KeyDef(String id, String label, int color, String model, int uses) {}

    public static final Map<String, KeyDef> KEYS = Map.ofEntries(
            key("guard", "охраны", 0x5599FF, "kluch_1", 1),
            key("electric", "электрощитовой", 0xFFDD55, "kluch_14", 1),
            key("library", "библиотеки", 0xB6520F, "kluch_15", 1),
            key("generator", "генераторной", 0x55DD77, "kluch_5", 1),
            key("secretary", "кабинета секретаря", 0xFF77FF, "kluch_9", 1),
            key("kitchen", "кухни", 0xCD6864, "kluch_10", 2),
            key("workshop", "мастерской", 0xFFA500, "kluch_17", 1),
            key("counselor", "вожатской", 0x55DD77, "kluch_18", 1),
            key("tower", "вышки", 0xFFAA00, "kluch_19", 1),
            key("exit", "запасного выхода", 0x33AAAA, "kluch_20", 1),
            key("boat", "лодочной станции", 0x55FFFF, "kluch_21", 1),
            key("director", "кабинета директора", 0xAA00AA, "kluch_11", 1),
            key("snegur", "комнаты Снегура", 0x88CCFF, "kluch_12", 1),
            key("W-house_1", "первого склада", 0xBB8844, "kluch_2", 1),
            key("W-house_2", "второго склада", 0xCC9955, "kluch_3", 1),
            key("security", "комнаты охраны", 0x5599FF, "kluch_1", 1),
            key("garage", "гаража", 0x999999, "kluch_17", 1),
            key("cellar", "подвала", 0x887766, "kluch_8", 1),
            key("room of control", "комнаты управления", 0x44BBBB, "kluch_7", 1),
            key("engineering", "инженерной", 0xFFAA55, "kluch_13", 1),
            key("medpoint", "медпункта", 0xFF5555, "kluch_4", 2));

    private static Map.Entry<String, KeyDef> key(String id, String label, int color, String model, int uses) {
        return Map.entry(id, new KeyDef(id, label, color, model, uses));
    }

    public static ItemStack base(Item item, String mid, String model, Text name) {
        ItemStack s = new ItemStack(item);
        NbtCompound n = new NbtCompound();
        n.putString("mid", mid);
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
        if (model != null) s.set(DataComponentTypes.ITEM_MODEL, Identifier.ofVanilla(model));
        s.set(DataComponentTypes.ITEM_NAME, name);
        s.set(DataComponentTypes.MAX_STACK_SIZE, 1);
        return s;
    }

    private static Text name(String s, int color) {
        return Text.literal(s).styled(st -> st.withColor(TextColor.fromRgb(color)).withItalic(false));
    }

    private static void lore(ItemStack s, String... lines) {
        s.set(DataComponentTypes.LORE, new LoreComponent(java.util.Arrays.stream(lines)
                .map(l -> (Text) Text.literal(l).styled(st -> st.withColor(0x8A8F98).withItalic(false))).toList()));
    }

    public static ItemStack coal() {
        ItemStack s = base(net.minecraft.item.Items.COAL, "coal", "coal", name("Уголь", 0x555555));
        lore(s, "ПКМ по костру — разжечь");
        return s;
    }

    public static int fill(ItemStack s) {
        NbtCompound n = data(s);
        return n.contains("fill") ? n.getInt("fill") : 100;
    }

    public static void setFill(ItemStack s, int fill) {
        NbtCompound n = data(s);
        n.putInt("fill", fill);
        setData(s, n);
    }

    /** Remaining durability of an item that has one, otherwise -1. */
    public static int percent(ItemStack s) {
        NbtCompound n = data(s);
        if (mid(s).equals("fuel")) return fill(s);
        if (n.contains("dur")) return n.getInt("dur") * 100 / 4;
        if (n.getInt("max") > 1) return n.getInt("uses") * 100 / n.getInt("max");
        return -1;
    }

    public static float worldLift(ItemStack s) {
        var model = s.get(DataComponentTypes.ITEM_MODEL);
        String id = model == null ? "" : model.getPath();
        if (id.equals("medicaments") || id.equals("izolenta")) return 5 / 16f;
        return id.startsWith("kluch_") && !id.equals("kluch_16") ? 3 / 16f : 0;
    }

    public static int weight(ItemStack s) {
        String m = mid(s);
        if (m.equals("fuel") || m.equals("motor_full")) return 3;
        if (m.equals("medkit") || m.equals("radio") || m.equals("motor_body") || m.startsWith("motor_part")) return 2;
        if (m.equals("battery") || m.equals("pills") || m.equals("screwdriver")) return 1;
        if (m.equals("key") && data(s).getString("key").equals("crowbar")) return 2;
        return 0;
    }

    public static String mid(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? "" : c.copyNbt().getString("mid");
    }

    public static NbtCompound data(ItemStack s) {
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        return c == null ? new NbtCompound() : c.copyNbt();
    }

    public static void setData(ItemStack s, NbtCompound n) {
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
    }

    // ---------------- Keys & tools ----------------
    public static ItemStack key(String id) {
        return key(id, KEYS.get(id).uses);
    }

    public static ItemStack key(String id, int uses) {
        KeyDef k = KEYS.get(id);
        ItemStack s = base(net.minecraft.item.Items.TRIPWIRE_HOOK, "key", k.model,
                Text.literal("Ключ от ").styled(st -> st.withColor(0xB0B4BC).withItalic(false)).append(name(k.label, k.color)));
        NbtCompound n = data(s);
        n.putString("key", id);
        n.putInt("uses", uses);
        n.putInt("max", uses);
        setData(s, n);
        lore(s, "Подойдите к двери и нажмите ПКМ", uses > 1 ? "Использований: " + uses : "Одноразовый");
        return s;
    }

    public static ItemStack crowbar() {
        ItemStack s = base(net.minecraft.item.Items.TRIPWIRE_HOOK, "key", "kluch_16", name("Монтировка", 0xFFAA00));
        NbtCompound n = data(s);
        n.putString("key", "crowbar");
        n.putInt("dur", 4);
        setData(s, n);
        crowbarLore(s, 4);
        return s;
    }

    public static void crowbarLore(ItemStack s, int dur) {
        lore(s, "Прочность: " + dur + "/4", "Удар по маньяку — 1 (оглушение 3–5 с)", "Снять капкан — 1", "Снять доски с двери — 2", "Разобрать подъёмник — 2");
    }

    public static ItemStack fuel() {
        ItemStack s = base(net.minecraft.item.Items.PAPER, "fuel", "kanistra", name("Канистра топлива", 0xFFD34D));
        lore(s, "Нужна для грузовика, лодки и генераторов");
        return s;
    }

    public static ItemStack screwdriver() {
        ItemStack s = base(net.minecraft.item.Items.IRON_NUGGET, "screwdriver", "otvertka", name("Отвёртка", 0x5599FF));
        lore(s, "Нужна для ремонта электрощитка");
        return s;
    }

    public static ItemStack tape() {
        ItemStack s = base(net.minecraft.item.Items.HEART_OF_THE_SEA, "tape", "izolenta", name("Изолента", 0x55FFFF));
        lore(s, "Нужна для ремонта провода телефона");
        return s;
    }

    public static ItemStack phoneTube() {
        ItemStack s = base(net.minecraft.item.Items.IRON_INGOT, "phone_tube", "telefon", name("Трубка телефона", 0xFFD34D));
        lore(s, "Держите трубку в руке во время звонка");
        return s;
    }

    public static ItemStack factoryExitNote(String code) {
        ItemStack s = base(net.minecraft.item.Items.PAPER, "factory_exit_note", null, name("Записка с кодом", 0xFFD98A));
        lore(s, "Код разрешения: " + code, "Компьютер директора");
        return s;
    }

    public static ItemStack factoryFork() {
        ItemStack s = base(net.minecraft.item.Items.IRON_NUGGET, "factory_fork", "factory_fork",
                name("Вила подъёмника", 0xB0B4BC));
        lore(s, "Удерживайте ПКМ для зарядки", "Отпустите ПКМ, чтобы метнуть");
        return s;
    }

    public static ItemStack battery() {
        ItemStack s = base(net.minecraft.item.Items.REDSTONE, "battery", "battery", name("Батарейка", 0xFF5555));
        lore(s, "Нужно 3 штуки, чтобы зарядить рацию");
        return s;
    }

    public static ItemStack motorPart(String part) {
        String label = switch (part) {
            case "body" -> "Корпус мотора";
            case "part_1" -> "Деталь мотора I";
            case "part_2" -> "Деталь мотора II";
            default -> "Деталь мотора III";
        };
        ItemStack s = base(net.minecraft.item.Items.IRON_INGOT, "motor_" + part, "motor_" + part, name(label, 0xFFAA00));
        lore(s, "Соберите мотор на верстаке в мастерской");
        return s;
    }

    public static ItemStack motorFull() {
        ItemStack s = base(net.minecraft.item.Items.IRON_INGOT, "motor_full", "motor_full", name("Собранный мотор", 0xFFAA00));
        lore(s, "Установите его на лодку");
        return s;
    }

    public static ItemStack radio() {
        ItemStack s = base(net.minecraft.item.Items.IRON_INGOT, "radio", "radio", name("Рация", 0x55FF55));
        s.set(DataComponentTypes.CONSUMABLE, ConsumableComponent.builder().consumeSeconds(10f)
                .useAction(UseAction.SPYGLASS)
                .sound(net.minecraft.registry.entry.RegistryEntry.of(net.minecraft.sound.SoundEvents.INTENTIONALLY_EMPTY))
                .consumeParticles(false).build());
        lore(s, "Удерживайте ПКМ, чтобы вызвать полицию", "Маньяк узнает об этом!");
        return s;
    }

    public static ItemStack pills() {
        ItemStack s = base(net.minecraft.item.Items.COPPER_INGOT, "pills", "med_box", name("Таблетки", 0xFF7777));
        s.set(DataComponentTypes.CONSUMABLE, ConsumableComponent.builder().consumeSeconds(3f)
                .useAction(UseAction.EAT).consumeParticles(false).build());
        lore(s, "+1 ❤ · удерживайте ПКМ 3 с", "Не злоупотребляйте");
        return s;
    }

    public static ItemStack medkit() {
        ItemStack s = base(net.minecraft.item.Items.BOOK, "medkit", "medicaments", name("Аптечка", 0xFF3333));
        s.set(DataComponentTypes.CONSUMABLE, ConsumableComponent.builder().consumeSeconds(7f)
                .useAction(UseAction.EAT).consumeParticles(false).build());
        lore(s, "Полное лечение · удерживайте ПКМ 7 с");
        return s;
    }

    public static ItemStack bearTrap() {
        ItemStack s = base(net.minecraft.item.Items.IRON_NUGGET, "bear_trap", "bear_trap", name("Капкан", 0xB0B4BC));
        lore(s, "ПКМ — поставить под ноги");
        return s;
    }

    public static ItemStack wire(boolean secondEnd) {
        ItemStack s = base(net.minecraft.item.Items.LEAD, secondEnd ? "wire_end" : "wire", secondEnd ? "tripwire_end" : "tripwire",
                name(secondEnd ? "Растяжка (второй конец)" : "Растяжка", 0xB0B4BC));
        lore(s, secondEnd ? "ПКМ — второй конец (до 5 блоков)" : "ПКМ — поставить первый конец");
        return s;
    }

    public static ItemStack stunGrenade() {
        ItemStack s = base(net.minecraft.item.Items.SNOWBALL, "stun_grenade", "granade", name("Светошумовая граната", 0xFFDD55));
        lore(s, "ПКМ — бросить", "Оглушает маньяков в радиусе 5 блоков на 3 с");
        return s;
    }

    public static ItemStack shears() {
        ItemStack s = base(net.minecraft.item.Items.SHEARS, "shears", "boltorez", name("Кусачки", 0xB0B4BC));
        NbtCompound n = data(s);
        n.putInt("uses", 1);
        setData(s, n);
        lore(s, "ПКМ рядом с растяжкой или капканом — перерезать", "Одно использование");
        return s;
    }

    public static ItemStack snowball() {
        ItemStack s = base(net.minecraft.item.Items.SNOWBALL, "snowball", null, name("Снежок", 0x88DDFF));
        lore(s, "Попадание сбивает с ног на 3 с");
        return s;
    }

    public static ItemStack maniacAxe(MinecraftServer server) {
        ItemStack s = base(net.minecraft.item.Items.IRON_AXE, "axe", null, name("Топор маньяка", 0xCC2222));
        s.set(DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
        s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.ATTACK_DAMAGE, new EntityAttributeModifier(Identifier.of("maniac", "axe_dmg"), 2, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .add(EntityAttributes.ATTACK_SPEED, new EntityAttributeModifier(Identifier.of("maniac", "axe_spd"), 16, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .build().withShowInTooltip(false));
        return s;
    }

    public static ItemStack maniacMask(MinecraftServer server) {
        ItemStack s = base(net.minecraft.item.Items.CHAINMAIL_HELMET, "mask", "maniac_mask", name("Маска маньяка", 0xCC2222));
        s.set(DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
        var reg = server.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        s.addEnchantment(reg.getOrThrow(Enchantments.BINDING_CURSE), 1);
        return s;
    }

    public static ItemStack baton() {
        ItemStack s = base(net.minecraft.item.Items.STICK, "baton", "baton", name("Дубинка", 0x5599FF));
        s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
                .add(EntityAttributes.ATTACK_DAMAGE, new EntityAttributeModifier(Identifier.of("maniac", "baton_dmg"), 2, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
                .build().withShowInTooltip(false));
        lore(s, "Обезвредьте маньяка");
        return s;
    }

    public static List<ItemStack> policeArmor() {
        ItemStack chest = new ItemStack(net.minecraft.item.Items.LEATHER_CHESTPLATE);
        chest.set(DataComponentTypes.DYED_COLOR, new net.minecraft.component.type.DyedColorComponent(0x1D2B53, false));
        ItemStack legs = new ItemStack(net.minecraft.item.Items.LEATHER_LEGGINGS);
        legs.set(DataComponentTypes.DYED_COLOR, new net.minecraft.component.type.DyedColorComponent(0x1D2B53, false));
        return List.of(chest, legs);
    }

    public static Formatting none() { return Formatting.RESET; }
}
