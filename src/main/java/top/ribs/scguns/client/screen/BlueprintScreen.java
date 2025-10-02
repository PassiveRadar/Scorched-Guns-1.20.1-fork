package top.ribs.scguns.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import top.ribs.scguns.network.PacketHandler;
import top.ribs.scguns.network.message.C2SMessageSetBlueprintRecipe;

import java.util.*;

@OnlyIn(Dist.CLIENT)
public class BlueprintScreen extends Screen {

    public static final ResourceLocation BLUEPRINT_TEXTURE = new ResourceLocation("scguns", "textures/gui/blueprint.png");
    protected static final int IMAGE_WIDTH = 192;
    protected static final int IMAGE_HEIGHT = 192;

    private static final int GRID_WIDTH = 4;
    private static final int GRID_HEIGHT = 3;
    private static final int GRID_SIZE = GRID_WIDTH * GRID_HEIGHT;
    private static final int BLUEPRINT_SLOT_INDEX = GRID_SIZE;
    private static final int RESULT_SLOT_INDEX = GRID_SIZE + 1;
    private static final int TOTAL_SLOTS = GRID_SIZE + 2;

    private static final int SLOT_SIZE = 18; // Use 18 to include padding
    private final List<RecipeSlot> recipeSlots = new ArrayList<>();
    private final InteractionHand hand;
    private final ItemStack[] recipeItems = new ItemStack[TOTAL_SLOTS];

    private int currentPage = 0;
    private int maxPages = 0;
    private Button nextPageButton;
    private Button prevPageButton;

    private final ItemStack blueprintStack;
    private final List<GunBenchRecipe> availableRecipes = new ArrayList<>();

    private static final List<String> GUN_ORDER = Arrays.asList(
            "flintlock_pistol", "handcannon", "musket", "blunderbuss", "doublet", "repeating_musket", "laser_musket", "plasmabuss",
            "pax", "winnie", "callwell", "callwell_conversion", "callwell_terminal", "saketini", "big_bore",
            "scrapper", "rusty_gnat", "umax_pistol", "makeshift_rifle", "boomstick", "bruiser", "llr_director", "birdfeeder", "arc_worker",
            "defender_pistol", "trenchur", "greaser_smg", "m3_carabine", "m3_marksman","combat_shotgun", "venturi", "iron_javelin", "iron_spear", "auvtomag", "pulsar", "gyrojet_pistol", "brawler", "crusader", "mk43_rifle", "rocket_rifle", "ultra_knight_hawk",
            "floundergat", "marlin", "bomb_lance", "hullbreaker", "sequoia",
            "mokova", "mak_mkii", "turnpike", "killer_23", "homemaker", "kalaskah", "basker", "tl_runner", "stigg",
            "krauser", "soul_drummer", "uppercut", "micina", "valora", "prush_gun", "lockewood", "rg_jigsaw", "inertial", "mas_55", "plasgun", "cyclone", "shard_culler",
            "m22_waltz", "waltz_conversion", "osgood_50", "grandle_og", "grandle", "cogloader", "gale", "jackhammer", "howler", "howler_conversion", "gauss_rifle", "niami", "spitfire", "gattaler", "thunderhead", "scratches", "cr4k_mining_laser", "dozier_rl",
            "empty_blasphemy", "pyroclastic_flow", "freyr", "mangalitsa", "vulcanic_repeater", "super_shotgun",
            "whispers", "echoes_2", "sculk_resonator", "forlorn_hope",
            "carapice", "shellurker", "weevil", "dark_matter", "lone_wonder", "raygun",
            "prima_materia", "rat_king_and_queen", "locust", "newborn_cyst", "earths_corpse", "flayed_god", "nervepinch", "terra_incognita", "astella",
            "exo_suit_helmet", "exo_suit_chestplate", "exo_suit_leggings", "exo_suit_boots"
    );

    private record RecipeSlot(int x, int y, int index) {}

    public static class BlueprintPageButton extends Button {
        public BlueprintPageButton(int x, int y, Component text, OnPress onPress) {
            super(x, y, 20, 20, text, onPress, DEFAULT_NARRATION);
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            Minecraft.getInstance().player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F);
        }
    }

    public BlueprintScreen(ItemStack blueprintStack, Player player, InteractionHand hand) {
        super(Component.translatable("screen.scguns.blueprint.title"));
        this.blueprintStack = blueprintStack;
        this.hand = hand;
        Arrays.fill(recipeItems, ItemStack.EMPTY);
        loadAvailableRecipes();
        loadActiveRecipeAsCurrentPage();
    }

    private void loadActiveRecipeAsCurrentPage() {
        ResourceLocation activeRecipeId = getActiveRecipe(blueprintStack);
        if (activeRecipeId != null) {
            for (int i = 0; i < availableRecipes.size(); i++) {
                if (availableRecipes.get(i).getId().equals(activeRecipeId)) {
                    this.currentPage = i;
                    break;
                }
            }
        }
        loadCurrentPageRecipe();
    }

    private void loadCurrentPageRecipe() {
        if (currentPage >= 0 && currentPage < availableRecipes.size()) {
            GunBenchRecipe recipe = availableRecipes.get(currentPage);
            loadRecipeIntoSlots(recipe);
        } else {
            clearRecipeItems();
        }
    }

    @Override
    protected void init() {
        super.init();
        this.setupRecipeSlots();
        this.createMenuControls();
        this.updatePageButtonStates();
    }

    private void setupRecipeSlots() {
        recipeSlots.clear();
        int left = (this.width - IMAGE_WIDTH) / 2;
        int top = 2;

        int gridStartX = left + 25;
        int gridStartY = top + 16;
        for (int row = 0; row < GRID_HEIGHT; ++row) {
            for (int col = 0; col < GRID_WIDTH; ++col) {
                int index = col + row * GRID_WIDTH;
                recipeSlots.add(new RecipeSlot(gridStartX + col * 18, gridStartY + row * 18, index));
            }
        }

        recipeSlots.add(new RecipeSlot(left + 115, top + 16, BLUEPRINT_SLOT_INDEX));
        recipeSlots.add(new RecipeSlot(left + 139, top + 43, RESULT_SLOT_INDEX));
    }

    protected void createMenuControls() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> this.onClose()).bounds(this.width / 2 - 100, 196, 200, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("screen.scguns.blueprint.button.set_recipe"), (button) -> this.setActiveRecipe()).bounds(this.width / 2 - 100, 220, 200, 20).build());
        createPageControls();
    }

    private void setActiveRecipe() {
        if (currentPage >= 0 && currentPage < availableRecipes.size()) {
            GunBenchRecipe currentRecipe = availableRecipes.get(currentPage);
            PacketHandler.getPlayChannel().sendToServer(new C2SMessageSetBlueprintRecipe(hand, currentRecipe.getId().toString()));
            saveActiveRecipe(blueprintStack, currentRecipe);
        }
        this.onClose();
    }

    private void createPageControls() {
        int centerX = (this.width - IMAGE_WIDTH) / 2;
        int centerY = 2;
        int buttonY = centerY + IMAGE_HEIGHT - 40;
        int rightSide = centerX + IMAGE_WIDTH - 35;

        this.prevPageButton = this.addRenderableWidget(new BlueprintPageButton(rightSide - 40, buttonY, Component.literal("<"), (button) -> this.previousPage()));
        this.nextPageButton = this.addRenderableWidget(new BlueprintPageButton(rightSide - 15, buttonY, Component.literal(">"), (button) -> this.nextPage()));
    }

    private void previousPage() {
        if (currentPage > 0) {
            currentPage--;
            loadCurrentPageRecipe();
            updatePageButtonStates();
        }
    }

    private void nextPage() {
        if (currentPage < maxPages - 1) {
            currentPage++;
            loadCurrentPageRecipe();
            updatePageButtonStates();
        }
    }

    private void updatePageButtonStates() {
        if (prevPageButton != null) prevPageButton.active = currentPage > 0;
        if (nextPageButton != null) nextPageButton.active = currentPage < maxPages - 1;
    }

    private void loadAvailableRecipes() {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        availableRecipes.clear();
        List<GunBenchRecipe> allRecipes = level.getRecipeManager().getAllRecipesFor(GunBenchRecipe.Type.INSTANCE);

        for (GunBenchRecipe recipe : allRecipes) {
            if (recipe.getBlueprint().test(blueprintStack)) {
                availableRecipes.add(recipe);
            }
        }
        sortRecipesByProgression();
        maxPages = Math.max(1, availableRecipes.size());
        if (currentPage >= maxPages) currentPage = maxPages - 1;
    }

    private void sortRecipesByProgression() {
        availableRecipes.sort(Comparator.comparingInt(recipe -> {
            Level level = Minecraft.getInstance().level;
            String itemName = getItemNameFromRecipe(recipe, level);
            return getOrderIndex(itemName);
        }));
    }

    private String getItemNameFromRecipe(GunBenchRecipe recipe, Level level) {
        if (level == null) return "";
        ItemStack resultItem = recipe.getResultItem(level.registryAccess());
        if (!resultItem.isEmpty()) {
            ResourceLocation itemLocation = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(resultItem.getItem());
            if (itemLocation != null) return itemLocation.getPath();
        }
        return "";
    }

    private int getOrderIndex(String itemName) {
        int index = GUN_ORDER.indexOf(itemName);
        return index == -1 ? Integer.MAX_VALUE : index;
    }

    private void loadRecipeIntoSlots(GunBenchRecipe recipe) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        clearRecipeItems();

        NonNullList<Ingredient> ingredients = recipe.getIngredients();
        // Determine the top-left corner of the shrunk recipe pattern to offset rendering
        int recipeWidth = recipe.getWidth();
        int offsetX = (GRID_WIDTH - recipe.getWidth()) / 2;
        int offsetY = (GRID_HEIGHT - recipe.getHeight()) / 2;

        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ingredient = ingredients.get(i);
            if (!ingredient.isEmpty()) {
                ItemStack[] stacks = ingredient.getItems();
                if (stacks.length > 0) {
                    int x = i % recipeWidth;
                    int y = i / recipeWidth;
                    int gridIndex = (x + offsetX) + (y + offsetY) * GRID_WIDTH;
                    if(gridIndex < GRID_SIZE) {
                        recipeItems[gridIndex] = stacks[0].copy();
                    }
                }
            }
        }

        if (!recipe.getBlueprint().isEmpty()) {
            ItemStack[] blueprintStacks = recipe.getBlueprint().getItems();
            if (blueprintStacks.length > 0) recipeItems[BLUEPRINT_SLOT_INDEX] = blueprintStacks[0].copy();
        }

        recipeItems[RESULT_SLOT_INDEX] = recipe.getResultItem(level.registryAccess()).copy();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);
        int centerX = (this.width - IMAGE_WIDTH) / 2;
        int centerY = 2;
        guiGraphics.blit(BLUEPRINT_TEXTURE, centerX, centerY, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
        renderRecipeSlots(guiGraphics);
        renderGunInfo(guiGraphics, centerX, centerY);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderItemTooltips(guiGraphics, mouseX, mouseY);
    }

    private void renderGunInfo(GuiGraphics guiGraphics, int centerX, int centerY) {
        if (currentPage < availableRecipes.size()) {
            GunBenchRecipe recipe = availableRecipes.get(currentPage);
            Level level = Minecraft.getInstance().level;
            if (level == null) return;
            ItemStack resultItem = recipe.getResultItem(level.registryAccess());
            if (!resultItem.isEmpty()) {
                String gunName = Component.translatable(resultItem.getDescriptionId()).getString();
                PoseStack poseStack = guiGraphics.pose();
                int titleY = centerY + 77;
                poseStack.pushPose();
                poseStack.scale(1.1f, 1.1f, 1.0f);
                int scaledX = (int) ((centerX + 30) / 1.1f);
                int scaledY = (int) (titleY / 1.1f);
                guiGraphics.drawString(this.font, gunName, scaledX, scaledY, 0x212057, false);
                poseStack.popPose();
                int titleHeight = (int) (this.font.lineHeight * 1.1f);
                int descriptionY = titleY + titleHeight + 6;
                String descriptionKey = resultItem.getDescriptionId() + ".desc";
                String description = Component.translatable(descriptionKey).getString();
                if (description.equals(descriptionKey)) {
                    description = Component.translatable("scguns.desc.unknown").getString();
                }
                int maxWidth = IMAGE_WIDTH - 30;
                List<String> wrappedLines = wrapText(description, maxWidth);
                poseStack.pushPose();
                poseStack.scale(0.9f, 0.9f, 1.0f);
                for (int i = 0; i < wrappedLines.size(); i++) {
                    int scaledDescX = (int) ((centerX + 22) / 0.9f);
                    int scaledDescY = (int) ((descriptionY + (i * this.font.lineHeight)) / 0.9f);
                    guiGraphics.drawString(this.font, wrappedLines.get(i), scaledDescX, scaledDescY, 0x4A496B, false);
                }
                poseStack.popPose();
            }
        }
    }

    private List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) return lines;

        String[] words = text.split(" ");
        StringBuilder currentLine = new StringBuilder();
        for (String word : words) {
            String testLine = currentLine.length() > 0 ? currentLine + " " + word : word;
            if (this.font.width(testLine) <= maxWidth) {
                currentLine.append(currentLine.length() > 0 ? " " : "").append(word);
            } else {
                lines.add(currentLine.toString());
                currentLine = new StringBuilder(word);
            }
        }
        if (currentLine.length() > 0) lines.add(currentLine.toString());
        return lines;
    }

    private void renderRecipeSlots(GuiGraphics guiGraphics) {
        for (RecipeSlot slot : recipeSlots) {
            ItemStack itemStack = recipeItems[slot.index];
            if (!itemStack.isEmpty()) {
                guiGraphics.renderItem(itemStack, slot.x + 1, slot.y + 1);
                guiGraphics.renderItemDecorations(this.font, itemStack, slot.x + 1, slot.y + 1);
            }
        }
    }

    private void renderItemTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        for (RecipeSlot slot : recipeSlots) {
            if (isMouseOverSlot(slot, mouseX, mouseY)) {
                ItemStack itemStack = recipeItems[slot.index];
                if (!itemStack.isEmpty()) {
                    guiGraphics.renderTooltip(this.font, itemStack, mouseX, mouseY);
                }
                break;
            }
        }
    }

    private boolean isMouseOverSlot(RecipeSlot slot, int mouseX, int mouseY) {
        return mouseX >= slot.x && mouseX < slot.x + SLOT_SIZE && mouseY >= slot.y && mouseY < slot.y + SLOT_SIZE;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private void clearRecipeItems() {
        Arrays.fill(recipeItems, ItemStack.EMPTY);
    }

    private void saveActiveRecipe(ItemStack blueprint, GunBenchRecipe recipe) {
        blueprint.getOrCreateTag().putString("ActiveRecipe", recipe.getId().toString());
    }

    public static ResourceLocation getActiveRecipe(ItemStack blueprint) {
        if (blueprint.hasTag() && blueprint.getTag().contains("ActiveRecipe")) {
            return new ResourceLocation(blueprint.getTag().getString("ActiveRecipe"));
        }
        return null;
    }
}
