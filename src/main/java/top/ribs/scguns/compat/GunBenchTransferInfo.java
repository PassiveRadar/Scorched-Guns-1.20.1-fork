package top.ribs.scguns.compat;

import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferInfo;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import top.ribs.scguns.client.screen.GunBenchMenu;
import top.ribs.scguns.client.screen.GunBenchRecipe;
import top.ribs.scguns.client.screen.ModMenuTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class GunBenchTransferInfo implements IRecipeTransferInfo<GunBenchMenu, GunBenchRecipe> {

    // CORRECTED: Constants must match the actual GunBenchMenu
    private static final int GRID_WIDTH = 4;
    private static final int GRID_HEIGHT = 3;
    private static final int GRID_SIZE = GRID_WIDTH * GRID_HEIGHT; // 12
    private static final int BLUEPRINT_SLOT_INDEX = GRID_SIZE; // 12
    private static final int RESULT_SLOT_INDEX = GRID_SIZE + 1; // 13
    public static final int CONTAINER_SIZE = GRID_SIZE + 2; // 14

    @Override
    public Class<GunBenchMenu> getContainerClass() {
        return GunBenchMenu.class;
    }

    @Override
    public Optional<MenuType<GunBenchMenu>> getMenuType() {
        return Optional.of(ModMenuTypes.GUN_BENCH.get());
    }

    @Override
    public RecipeType<GunBenchRecipe> getRecipeType() {
        return GunBenchCategory.GUN_BENCH_TYPE;
    }

    @Override
    public boolean canHandle(GunBenchMenu container, GunBenchRecipe recipe) {
        return true;
    }

    @Override
    public List<Slot> getRecipeSlots(GunBenchMenu container, GunBenchRecipe recipe) {
        List<Slot> slots = new ArrayList<>();
        // Get only the grid ingredients, NOT the blueprint
        final var ingredients = recipe.getIngredients();

        for (int i = 0; i < ingredients.size(); i++) {
            // We only care about placing non-empty ingredients
            if (!ingredients.get(i).isEmpty()) {
                // Get the ingredient's position within its own pattern
                int recipeX = i % recipe.getWidth();
                int recipeY = i / recipe.getWidth();

                // Calculate the actual slot index in the 4x3 menu grid
                int gridIndex = recipeX + (recipeY * GRID_WIDTH);

                if (gridIndex < GRID_SIZE) {
                    slots.add(container.getSlot(gridIndex));
                }
            }
        }

        // Handle the blueprint separately and add its specific slot
        if (!recipe.getBlueprint().isEmpty()) {
            slots.add(container.getSlot(BLUEPRINT_SLOT_INDEX));
        }

        return slots;
    }

    @Override
    public List<Slot> getInventorySlots(GunBenchMenu container, GunBenchRecipe recipe) {
        List<Slot> slots = new ArrayList<>();
        // Player inventory starts after the container slots (14 slots total)
        for (int i = CONTAINER_SIZE; i < container.slots.size(); i++) {
            slots.add(container.getSlot(i));
        }
        return slots;
    }
}