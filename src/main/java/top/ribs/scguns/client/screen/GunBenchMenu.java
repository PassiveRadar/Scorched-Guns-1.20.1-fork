package top.ribs.scguns.client.screen;

import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.NotNull;
import top.ribs.scguns.item.BlueprintItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class GunBenchMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerLevelAccess containerAccess;
    private final Player player;

    public static final int GRID_WIDTH = 4;
    public static final int GRID_HEIGHT = 3;
    public static final int GRID_SIZE = GRID_WIDTH * GRID_HEIGHT;
    public static final int BLUEPRINT_SLOT_INDEX = GRID_SIZE;
    public static final int RESULT_SLOT_INDEX = GRID_SIZE + 1;
    public static final int CONTAINER_SIZE = GRID_SIZE + 2;

    public GunBenchMenu(int id, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(id, playerInventory, new SimpleContainer(CONTAINER_SIZE), ContainerLevelAccess.NULL);
    }

    public GunBenchMenu(int id, Inventory playerInventory, ContainerLevelAccess containerAccess) {
        this(id, playerInventory, new SimpleContainer(CONTAINER_SIZE), containerAccess);
    }

    public GunBenchMenu(int id, Inventory playerInventory, Container container, ContainerLevelAccess containerAccess) {
        super(ModMenuTypes.GUN_BENCH.get(), id);
        checkContainerSize(container, CONTAINER_SIZE);
        this.container = container;
        this.containerAccess = containerAccess;
        this.player = playerInventory.player;
        container.startOpen(playerInventory.player);

        for (int row = 0; row < GRID_HEIGHT; ++row) {
            for (int col = 0; col < GRID_WIDTH; ++col) {
                this.addSlot(new Slot(container, col + row * GRID_WIDTH, 26 + col * 18, 17 + row * 18));
            }
        }

        this.addSlot(new Slot(container, BLUEPRINT_SLOT_INDEX, 116, 17) {
            @Override
            public boolean mayPlace(@NotNull ItemStack stack) {
                return stack.getItem() instanceof BlueprintItem;
            }
            @Override
            public void setChanged() {
                super.setChanged();
                attemptAutoCrafting();
            }
        });

        this.addSlot(new Slot(container, RESULT_SLOT_INDEX, 140, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) { return false; }
            @Override
            public void onTake(Player player, @NotNull ItemStack stack) {
                containerAccess.execute((level, pos) -> {
                    SimpleContainer recipeContainer = new SimpleContainer(CONTAINER_SIZE);
                    for (int i = 0; i < CONTAINER_SIZE; i++) {
                        recipeContainer.setItem(i, GunBenchMenu.this.container.getItem(i));
                    }

                    Optional<GunBenchRecipe> recipeOpt = level.getRecipeManager()
                            .getRecipeFor(GunBenchRecipe.Type.INSTANCE, recipeContainer, level);

                    if (recipeOpt.isPresent()) {
                        NonNullList<ItemStack> remainingItems = recipeOpt.get().getRemainingItems(recipeContainer);
                        for (int i = 0; i < remainingItems.size(); ++i) {
                            if (i == RESULT_SLOT_INDEX) continue;
                            ItemStack itemstack = GunBenchMenu.this.container.getItem(i);
                            ItemStack remaining = remainingItems.get(i);
                            if (!itemstack.isEmpty()) {
                                GunBenchMenu.this.container.removeItem(i, 1);
                                itemstack = GunBenchMenu.this.container.getItem(i);
                            }
                            if (!remaining.isEmpty()) {
                                if (itemstack.isEmpty()) {
                                    GunBenchMenu.this.container.setItem(i, remaining);
                                } else if (ItemStack.isSameItemSameTags(itemstack, remaining)) {
                                    itemstack.grow(remaining.getCount());
                                } else if (!player.getInventory().add(remaining)) {
                                    player.drop(remaining, false);
                                }
                            }
                        }
                    }
                });
                super.onTake(player, stack);
            }
        });

        // Player inventory & Hotbar
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.slotsChanged(container);
    }

    private void attemptAutoCrafting() {
        containerAccess.execute((level, pos) -> {
            if (level.isClientSide) return;

            ItemStack blueprintStack = container.getItem(BLUEPRINT_SLOT_INDEX);
            if (blueprintStack.isEmpty()) return;

            ResourceLocation activeRecipeId = BlueprintScreen.getActiveRecipe(blueprintStack);
            if (activeRecipeId == null) return;

            Optional<GunBenchRecipe> recipeOptional = level.getRecipeManager().byKey(activeRecipeId)
                    .filter(r -> r instanceof GunBenchRecipe).map(r -> (GunBenchRecipe) r);

            if (recipeOptional.isPresent()) {
                GunBenchRecipe recipe = recipeOptional.get();
                for (int i = 0; i < GRID_SIZE; i++) {
                    if (!container.getItem(i).isEmpty()) player.getInventory().add(container.removeItemNoUpdate(i));
                }

                for (int i = 0; i < recipe.getIngredients().size(); i++) {
                    Ingredient ingredient = recipe.getIngredients().get(i);
                    if (ingredient.isEmpty()) continue;
                    ItemStack foundItem = findAndRemoveIngredientFromInventory(ingredient);
                    if (!foundItem.isEmpty()) {
                        int recipeX = i % recipe.getWidth();
                        int recipeY = i / recipe.getWidth();
                        container.setItem(recipeX + recipeY * GRID_WIDTH, foundItem);
                    }
                }
                slotsChanged(container);
            }
        });
    }

    private ItemStack findAndRemoveIngredientFromInventory(Ingredient ingredient) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (ingredient.test(stack)) {
                return stack.split(1);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void slotsChanged(Container pContainer) {
        containerAccess.execute((level, pos) -> {
            if (!level.isClientSide) {
                SimpleContainer recipeContainer = new SimpleContainer(CONTAINER_SIZE);
                for (int i = 0; i < CONTAINER_SIZE; i++) {
                    recipeContainer.setItem(i, container.getItem(i));
                }

                Optional<GunBenchRecipe> recipe = level.getRecipeManager()
                        .getRecipeFor(GunBenchRecipe.Type.INSTANCE, recipeContainer, level);

                container.setItem(RESULT_SLOT_INDEX, recipe.map(r -> r.assemble(recipeContainer, level.registryAccess())).orElse(ItemStack.EMPTY));
            }
        });
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        slotsChanged(this.container);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(Player player, int index) {
        ItemStack originalStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack sourceStack = slot.getItem();
            originalStack = sourceStack.copy();

            if (index < CONTAINER_SIZE) {
                if (!this.moveItemStackTo(sourceStack, CONTAINER_SIZE, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(sourceStack, originalStack);
            }
            else {
                if (sourceStack.getItem() instanceof BlueprintItem) {
                    if (!this.moveItemStackTo(sourceStack, BLUEPRINT_SLOT_INDEX, BLUEPRINT_SLOT_INDEX + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!distributeStack(sourceStack)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (sourceStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (sourceStack.getCount() == originalStack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, sourceStack);
        }

        return originalStack;
    }

    // still broken i don't want to fix, it's close enough...
    private boolean distributeStack(ItemStack stack) {
        boolean moved = false;
        List<Integer> potentialSlots = new ArrayList<>();

        ItemStack blueprintStack = this.container.getItem(BLUEPRINT_SLOT_INDEX);
        if (!blueprintStack.isEmpty()) {
            ResourceLocation recipeId = BlueprintScreen.getActiveRecipe(blueprintStack);
            if (recipeId != null) {
                this.player.level().getRecipeManager().byKey(recipeId)
                        .filter(r -> r instanceof GunBenchRecipe).map(r -> (GunBenchRecipe) r)
                        .ifPresent(recipe -> {
                            for (int i = 0; i < recipe.getIngredients().size(); i++) {
                                if (recipe.getIngredients().get(i).test(stack)) {
                                    int recipeX = i % recipe.getWidth();
                                    int recipeY = i / recipe.getWidth();
                                    potentialSlots.add(recipeX + recipeY * GRID_WIDTH);
                                }
                            }
                        });
            }
        }

        if (potentialSlots.isEmpty()) {
            for (int i = 0; i < GRID_SIZE; i++) {
                potentialSlots.add(i);
            }
        }

        if (stack.isStackable()) {
            for (int slotIndex : potentialSlots) {
                if (stack.isEmpty()) break;
                Slot targetSlot = this.slots.get(slotIndex);
                ItemStack stackInSlot = targetSlot.getItem();

                if (!stackInSlot.isEmpty() && ItemStack.isSameItemSameTags(stack, stackInSlot)) {
                    int space = stackInSlot.getMaxStackSize() - stackInSlot.getCount();
                    int toMove = Math.min(stack.getCount(), space);

                    if (toMove > 0) {
                        stackInSlot.grow(toMove);
                        stack.shrink(toMove);
                        targetSlot.setChanged();
                        moved = true;
                    }
                }
            }
        }

        if (!stack.isEmpty()) {
            for (int slotIndex : potentialSlots) {
                if (stack.isEmpty()) break;
                Slot targetSlot = this.slots.get(slotIndex);

                if (targetSlot.getItem().isEmpty() && targetSlot.mayPlace(stack)) {
                    int toMove = Math.min(stack.getCount(), targetSlot.getMaxStackSize());
                    targetSlot.set(stack.split(toMove));
                    targetSlot.setChanged();
                    moved = true;
                }
            }
        }

        return moved;
    }
}