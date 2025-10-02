package top.ribs.scguns.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.GhostRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import top.ribs.scguns.Reference;
import top.ribs.scguns.item.BlueprintItem;

import java.util.Optional;

public class GunBenchScreen extends AbstractContainerScreen<GunBenchMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Reference.MOD_ID, "textures/gui/gun_bench_gui.png");
    private final GhostRecipe ghostRecipe = new GhostRecipe();


    public GunBenchScreen(GunBenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);

        updateGhostRecipe();
    }

    private void updateGhostRecipe() {
        this.ghostRecipe.clear();

        ItemStack blueprintStack = this.menu.getSlot(GunBenchMenu.BLUEPRINT_SLOT_INDEX).getItem();
        if (blueprintStack.isEmpty() || !(blueprintStack.getItem() instanceof BlueprintItem)) {
            return;
        }

        ResourceLocation activeRecipeId = BlueprintScreen.getActiveRecipe(blueprintStack);
        if (activeRecipeId == null) {
            return;
        }

        Optional<GunBenchRecipe> recipeOpt = this.minecraft.level.getRecipeManager().byKey(activeRecipeId)
                .filter(r -> r instanceof GunBenchRecipe)
                .map(r -> (GunBenchRecipe) r);

        if (recipeOpt.isPresent()) {
            GunBenchRecipe recipe = recipeOpt.get();
            this.ghostRecipe.setRecipe(recipe);

            NonNullList<Ingredient> ingredients = recipe.getIngredients();
            for (int i = 0; i < ingredients.size(); i++) {
                Ingredient ingredient = ingredients.get(i);
                if (ingredient.isEmpty()) continue;

                int recipeX = i % recipe.getWidth();
                int recipeY = i / recipe.getWidth();
                int gridSlotIndex = recipeX + recipeY * GunBenchMenu.GRID_WIDTH;

                if (gridSlotIndex >= GunBenchMenu.GRID_SIZE) continue;

                Slot slot = this.menu.getSlot(gridSlotIndex);
                if (!slot.hasItem()) {
                    this.ghostRecipe.addIngredient(ingredient, slot.x, slot.y);
                }
            }
        }
    }

    private void renderGhostRecipeTooltip(GuiGraphics pGuiGraphics, int pX, int pY, int pMouseX, int pMouseY) {
        ItemStack itemstack = null;

        for(int i = 0; i < this.ghostRecipe.size(); ++i) {
            GhostRecipe.GhostIngredient ghostrecipe$ghostingredient = this.ghostRecipe.get(i);
            int j = ghostrecipe$ghostingredient.getX() + pX;
            int k = ghostrecipe$ghostingredient.getY() + pY;
            if (pMouseX >= j && pMouseY >= k && pMouseX < j + 16 && pMouseY < k + 16) {
                itemstack = ghostrecipe$ghostingredient.getItem();
            }
        }

        if (itemstack != null && this.minecraft.screen != null) {
            pGuiGraphics.renderComponentTooltip(this.minecraft.font, Screen.getTooltipFromItem(this.minecraft, itemstack), pMouseX, pMouseY, itemstack);
        }

    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(guiGraphics);
        super.render(guiGraphics, mouseX, mouseY, delta);

        this.ghostRecipe.render(guiGraphics, this.minecraft, this.leftPos, this.topPos, false, delta);

        this.renderTooltip(guiGraphics, mouseX, mouseY);
        this.renderGhostRecipeTooltip(guiGraphics, this.leftPos, this.topPos, mouseX, mouseY);
    }
}


