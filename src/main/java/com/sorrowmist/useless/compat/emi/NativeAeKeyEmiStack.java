package com.sorrowmist.useless.compat.emi;

import appeng.api.client.AEKeyRendering;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.AmountFormat;
import appeng.api.stacks.GenericStack;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.serializer.EmiIngredientSerializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** EMI representation of AE resources that have no item or fluid stack. */
final class NativeAeKeyEmiStack extends EmiStack {
    private final AEKey key;

    private NativeAeKeyEmiStack(AEKey key, long amount) {
        this.key = key;
        this.amount = amount;
    }

    static EmiStack of(GenericStack stack) {
        if (stack.what() instanceof AEItemKey item) return EmiStack.of(item.toStack(1), stack.amount());
        if (stack.what() instanceof AEFluidKey fluid) {
            var unit = fluid.toStack(1);
            return EmiStack.of(unit.getFluid(), unit.getTag(), stack.amount());
        }
        return new NativeAeKeyEmiStack(stack.what(), stack.amount());
    }

    @Override
    public EmiStack copy() {
        var copy = new NativeAeKeyEmiStack(key, amount);
        copy.comparison = comparison;
        copy.chance = chance;
        return copy.setRemainder(getRemainder());
    }

    @Override public boolean isEmpty() { return amount <= 0; }
    @Override public CompoundTag getNbt() { return null; }
    @Override public AEKey getKey() { return key; }
    @Override public ResourceLocation getId() { return key.getId(); }
    @Override public Component getName() { return key.getDisplayName(); }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float delta, int flags) {
        var minecraft = Minecraft.getInstance();
        if ((flags & RENDER_ICON) != 0) {
            if (AEKeyRendering.get(key.getType()) != null) {
                AEKeyRendering.drawInGui(minecraft, graphics, x, y, key);
            } else {
                graphics.drawString(minecraft.font, "?", x + 4, y + 4, 0xffffff, false);
            }
        }
        if ((flags & RENDER_AMOUNT) != 0 && amount > 1) {
            String label = key.formatAmount(amount, AmountFormat.SLOT);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.drawString(minecraft.font, label, x + 17 - minecraft.font.width(label), y + 9, 0xffffff, true);
            graphics.pose().popPose();
        }
    }

    @Override
    public List<Component> getTooltipText() {
        var tooltip = new ArrayList<>(AEKeyRendering.get(key.getType()) == null
                ? List.of(getName()) : AEKeyRendering.getTooltip(key));
        if (amount > 1) tooltip.add(Component.literal(key.formatAmount(amount, AmountFormat.FULL)));
        return tooltip;
    }

    @Override
    public List<ClientTooltipComponent> getTooltip() {
        var tooltip = new ArrayList<ClientTooltipComponent>();
        for (var line : getTooltipText()) tooltip.add(ClientTooltipComponent.create(line.getVisualOrderText()));
        tooltip.addAll(super.getTooltip());
        return tooltip;
    }

    static final class Serializer implements EmiIngredientSerializer<NativeAeKeyEmiStack> {
        @Override public String getType() { return "useless_mod:native_ae_key"; }

        @Override
        public JsonElement serialize(NativeAeKeyEmiStack stack) {
            var json = new JsonObject();
            json.addProperty("type", getType());
            json.addProperty("key", stack.key.toTagGeneric().toString());
            json.addProperty("amount", stack.amount);
            json.addProperty("chance", stack.chance);
            return json;
        }

        @Override
        public EmiIngredient deserialize(JsonElement element) {
            try {
                var json = element.getAsJsonObject();
                var key = AEKey.fromTagGeneric(TagParser.parseTag(json.get("key").getAsString()));
                long amount = json.get("amount").getAsLong();
                if (key == null || amount <= 0) return EmiStack.EMPTY;
                var stack = new NativeAeKeyEmiStack(key, amount);
                if (json.has("chance")) stack.setChance(json.get("chance").getAsFloat());
                return stack;
            } catch (CommandSyntaxException | RuntimeException exception) {
                return EmiStack.EMPTY;
            }
        }
    }
}
