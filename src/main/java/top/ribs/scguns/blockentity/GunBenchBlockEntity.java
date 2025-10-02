package top.ribs.scguns.blockentity;


import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import top.ribs.scguns.client.screen.BlueprintScreen;
import top.ribs.scguns.client.screen.GunBenchMenu;
import top.ribs.scguns.client.screen.GunBenchRecipe;
import top.ribs.scguns.init.ModBlockEntities;
import top.ribs.scguns.item.BlueprintItem;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;


public class GunBenchBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer  {
    private NonNullList<ItemStack> items = NonNullList.withSize(GunBenchMenu.CONTAINER_SIZE, ItemStack.EMPTY);

    private static final int[] SLOTS_FOR_EXTRACTION = new int[]{GunBenchMenu.RESULT_SLOT_INDEX};
    private static final int[] SLOTS_FOR_INSERTION = IntStream.range(0, GunBenchMenu.BLUEPRINT_SLOT_INDEX + 1).toArray();

    public GunBenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUN_BENCH.get(), pos, state);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, this.items);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, this.items);
    }

    public void dropContents(Level level, BlockPos pos) {
        SimpleContainer dropInventory = new SimpleContainer(this.items.size());
        for(int i = 0; i < this.items.size(); i++) {
            dropInventory.setItem(i, this.items.get(i));
        }
        dropInventory.setItem(GunBenchMenu.RESULT_SLOT_INDEX, ItemStack.EMPTY);
        Containers.dropContents(level, pos, dropInventory);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.gun_bench");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new GunBenchMenu(id, playerInventory, this, ContainerLevelAccess.create(this.level, this.worldPosition));
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack itemstack : this.items) {
            if (!itemstack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int index) {
        return this.items.get(index);
    }

    @Override
    public ItemStack removeItem(int index, int count) {
        if (index == GunBenchMenu.RESULT_SLOT_INDEX) {
            SimpleContainer recipeContainer = new SimpleContainer(this.getContainerSize());
            for (int i = 0; i < this.getContainerSize(); i++) {
                recipeContainer.setItem(i, this.getItem(i));
            }
            Optional<GunBenchRecipe> recipeOpt = this.level.getRecipeManager()
                    .getRecipeFor(GunBenchRecipe.Type.INSTANCE, recipeContainer, this.level);

            if (recipeOpt.isPresent()) {
                GunBenchRecipe recipe = recipeOpt.get();
                ItemStack resultStack = recipe.assemble(recipeContainer, this.level.registryAccess());

                if (resultStack.isEmpty()) {
                    return ItemStack.EMPTY; // i don't trust it.
                }

                NonNullList<ItemStack> remainingItems = recipe.getRemainingItems(recipeContainer);
                for (int i = 0; i < GunBenchMenu.GRID_SIZE; i++) {
                    this.getItem(i).shrink(1);

                    if (!remainingItems.get(i).isEmpty()) {
                        this.setItem(i, remainingItems.get(i));
                    }
                }

                this.setChanged();
                return resultStack;
            }

            return ItemStack.EMPTY;
        }

        return ContainerHelper.removeItem(this.items, index, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        return ContainerHelper.takeItem(this.items, index);
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        this.items.set(index, stack);
        if (stack.getCount() > this.getMaxStackSize()) stack.setCount(this.getMaxStackSize());
        this.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
    }

    @Override
    public boolean canPlaceItem(int index, ItemStack stack) {
        if (this.getItem(index).getCount() >= this.getMaxStackSize()) {
            return false;
        }
        if (index == GunBenchMenu.RESULT_SLOT_INDEX) {
            return false;
        }
        if (index == GunBenchMenu.BLUEPRINT_SLOT_INDEX) {
            return stack.getItem() instanceof BlueprintItem;
        }

        ItemStack blueprintStack = this.getItem(GunBenchMenu.BLUEPRINT_SLOT_INDEX);
        if (blueprintStack.isEmpty()) {
            return true;
        }

        ResourceLocation activeRecipeId = BlueprintScreen.getActiveRecipe(blueprintStack);
        if (activeRecipeId == null) {
            return true;
        }

        Optional<GunBenchRecipe> recipeOpt = this.level.getRecipeManager().byKey(activeRecipeId)
                .filter(r -> r instanceof GunBenchRecipe).map(r -> (GunBenchRecipe) r);

        if (recipeOpt.isEmpty()) {
            return true;
        }

        GunBenchRecipe recipe = recipeOpt.get();

        boolean isItemForRecipe = false;
        List<Integer> peerSlots = new ArrayList<>();

        for (int i = 0; i < recipe.getIngredients().size(); i++) {
            if (recipe.getIngredients().get(i).test(stack)) {
                isItemForRecipe = true;
                int recipeX = i % recipe.getWidth();
                int recipeY = i / recipe.getWidth();
                peerSlots.add(recipeX + recipeY * GunBenchMenu.GRID_WIDTH);
            }
        }

        if (!isItemForRecipe) {
            return false;
        }

        if (!peerSlots.contains(index)) {
            return false;
        }

        int currentSlotCount = this.getItem(index).getCount();
        for (int peerIndex : peerSlots) {
            if (this.getItem(peerIndex).getCount() < currentSlotCount) {
                return false;
            }
        }

        return true;
    }

    @Override
    public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction direction) {
        return direction != Direction.DOWN && this.canPlaceItem(index, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction direction) {
        return direction == Direction.DOWN && index == GunBenchMenu.RESULT_SLOT_INDEX;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.DOWN) {
            return SLOTS_FOR_EXTRACTION;
        }
        return SLOTS_FOR_INSERTION;
    }
}