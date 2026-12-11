package app.netlify.jinzo.simple_nbt.client;

import com.mojang.serialization.Codec;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.component.ComponentType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class Simple_nbtClient implements ClientModInitializer {
    static final Set<String> selected = new TreeSet<>();
    private static final Path file = FabricLoader.getInstance().getConfigDir().resolve("simple_nbt-components.txt");
    static boolean showCustomNbt = true;
    private static final String CUSTOM_NBT_DISABLED = "showCustomNbt=false";
    private boolean menuDown;

    public void onInitializeClient() {
        try {
            if (Files.exists(file)) {
                selected.addAll(Files.readAllLines(file));
                showCustomNbt = !selected.remove(CUSTOM_NBT_DISABLED);
            }
            else Collections.addAll(selected, "minecraft:damage", "minecraft:enchantments");
        } catch (IOException e) { log(e); }
        var category = KeyBinding.Category.create(Identifier.of("simple_nbt", "controls"));
        var show = bind("show", GLFW.GLFW_KEY_LEFT_ALT, category);
        var menu = bind("menu", GLFW.GLFW_KEY_N, category);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean down = held(client, menu);
            if (down && !menuDown && client.world != null && (client.currentScreen == null ||
                    client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>))
                client.setScreen(new ComponentScreen(client.currentScreen));
            menuDown = down;
        });
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            var client = MinecraftClient.getInstance();
            if (client.world == null || !held(client, show)) return;
            if (showCustomNbt) {
                append(stack, net.minecraft.component.DataComponentTypes.CUSTOM_DATA, "minecraft:custom_data", client, lines);
            }
            for (String name : selected) {
                Identifier id = Identifier.tryParse(name);
                if (!eligible(id)) continue;
                var component = Registries.DATA_COMPONENT_TYPE.get(id);
                if (component != null) append(stack, component, name, client, lines);
            }
        });
    }

    static boolean eligible(Identifier id) {
        return id != null && id.getNamespace().equals("minecraft") && !id.getPath().equals("custom_data");
    }

    private static <T> void append(ItemStack stack, ComponentType<T> type, String name, MinecraftClient client, List<Text> lines) {
        T value = stack.get(type);
        Codec<T> codec = type.getCodec();
        if (value == null || codec == null) return;
        codec.encodeStart(client.world.getRegistryManager().getOps(NbtOps.INSTANCE), value).result()
                .ifPresent(tag -> lines.add(Text.literal(name + ": " + tag)));
    }

    private static KeyBinding bind(String name, int code, KeyBinding.Category category) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.simple_nbt." + name, code, category));
    }

    private static boolean held(MinecraftClient client, KeyBinding binding) {
        if (!client.isWindowFocused() || binding.isUnbound()) return false;
        var key = KeyBindingHelper.getBoundKeyOf(binding);
        long window = client.getWindow().getHandle();
        if (key.getCategory() == InputUtil.Type.MOUSE)
            return GLFW.glfwGetMouseButton(window, key.getCode()) == GLFW.GLFW_PRESS;
        if (key.getCategory() == InputUtil.Type.SCANCODE) {
            for (int code = GLFW.GLFW_KEY_SPACE; code <= GLFW.GLFW_KEY_LAST; code++)
                if (GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS && GLFW.glfwGetKeyScancode(code) == key.getCode()) return true;
            return false;
        }
        return GLFW.glfwGetKey(window, key.getCode()) == GLFW.GLFW_PRESS;
    }

    static void save() {
        var settings = new ArrayList<>(selected);
        if (!showCustomNbt) settings.add(CUSTOM_NBT_DISABLED);
        try { Files.write(file, settings); } catch (IOException e) { log(e); }
    }

    private static void log(IOException e) {
        LoggerFactory.getLogger("simple_nbt").warn("Cannot access component selection {}", file, e);
    }
}
