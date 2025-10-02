package top.ribs.scguns.compat;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import top.ribs.scguns.Reference;
import top.ribs.scguns.client.screen.GunBenchRecipe;
import top.ribs.scguns.init.ModBlocks;

import java.awt.*;

public class GunBenchCategory implements IRecipeCategory<GunBenchRecipe> {

    public static final ResourceLocation UID = new ResourceLocation(Reference.MOD_ID, "gun_bench");
    public static final ResourceLocation TEXTURE = new ResourceLocation(Reference.MOD_ID, "textures/gui/gun_bench_gui.png");
    public static final RecipeType<GunBenchRecipe> GUN_BENCH_TYPE = new RecipeType<>(UID, GunBenchRecipe.class);
    private final IDrawable background;
    private final IDrawable icon;
    private final int offsetX = 22;
    private final int offsetY = 12;
    public GunBenchCategory(IGuiHelper helper) {
        this.background = helper.createDrawable(TEXTURE, offsetX, offsetY, 141, 59);
        this.icon = helper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(ModBlocks.GUN_BENCH.get()));
    }

    @Override
    public RecipeType<GunBenchRecipe> getRecipeType() {
        return GUN_BENCH_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.scguns.gun_bench");
    }

    @Override
    public IDrawable getBackground() {
        return this.background;
    }

    @Override
    public IDrawable getIcon() {
        return this.icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, GunBenchRecipe recipe, IFocusGroup focuses) {

        NonNullList<Ingredient> gridIngredients = recipe.getIngredients();
        int recipeWidth = recipe.getWidth();


        for (int i = 0; i < gridIngredients.size(); i++) {
            if (!gridIngredients.get(i).isEmpty()) {
                int x = i % recipeWidth;
                int y = i / recipeWidth;

                builder.addSlot(RecipeIngredientRole.INPUT, 4 + (x) * 18, 5 + (y) * 18)
                        .addIngredients(gridIngredients.get(i));
            }
        }

        Ingredient blueprint = recipe.getBlueprint();
        if (!blueprint.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, 94, 5)
                    .addIngredients(blueprint);
        }

        builder.addSlot(RecipeIngredientRole.OUTPUT, 118, 32)
                .addItemStack(recipe.getResultItem(null));
    }
}
