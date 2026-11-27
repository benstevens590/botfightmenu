package dev.botfight;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;

/** Server-only chest GUI: items can't be taken, clicking one starts that fight. */
public class MenuHandler extends GenericContainerScreenHandler {
    private final int rows;
    private final String dimensionId;

    public MenuHandler(int syncId, PlayerInventory playerInv, Inventory menu, int rows, String dimensionId) {
        super(typeFor(rows), syncId, playerInv, menu, rows);
        this.rows = rows;
        this.dimensionId = dimensionId;
    }

    private static ScreenHandlerType<GenericContainerScreenHandler> typeFor(int rows) {
        return switch (rows) {
            case 1 -> ScreenHandlerType.GENERIC_9X1;
            case 2 -> ScreenHandlerType.GENERIC_9X2;
            case 3 -> ScreenHandlerType.GENERIC_9X3;
            case 4 -> ScreenHandlerType.GENERIC_9X4;
            case 5 -> ScreenHandlerType.GENERIC_9X5;
            default -> ScreenHandlerType.GENERIC_9X6;
        };
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity player) {
        if (player instanceof ServerPlayerEntity sp
                && slotIndex >= 0 && slotIndex < rows * 9
                && slotIndex < BotFightMenu.presets.size()) {
            BotFightMenu.Preset preset = BotFightMenu.presets.get(slotIndex);
            sp.closeHandledScreen();
            FightRunner.start(sp, dimensionId, preset);
            return;
        }
        this.syncState();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return true;
    }
}
