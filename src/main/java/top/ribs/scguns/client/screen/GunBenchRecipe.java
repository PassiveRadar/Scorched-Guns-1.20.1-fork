package top.ribs.scguns.client.screen;

import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Set;

public class GunBenchRecipe implements Recipe<Container> {

    final int width;
    final int height;
    private final ResourceLocation id;
    private final ItemStack output;
    private final NonNullList<Ingredient> recipeItems;
    private final Ingredient blueprint;

    public GunBenchRecipe(ResourceLocation id, int width, int height, ItemStack output, NonNullList<Ingredient> recipeItems, Ingredient blueprint) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.output = output;
        this.recipeItems = recipeItems;
        this.blueprint = blueprint;
    }

    @Override
    public boolean matches(Container container, Level level) {
        if (!this.blueprint.test(container.getItem(GunBenchMenu.BLUEPRINT_SLOT_INDEX))) {
            return false;
        }

        for (int startX = 0; startX <= GunBenchMenu.GRID_WIDTH - this.width; ++startX) {
            for (int startY = 0; startY <= GunBenchMenu.GRID_HEIGHT - this.height; ++startY) {
                if (checkMatch(container, startX, startY)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Checks if the recipe pattern matches the grid at a given offset.
     * This is the core logic that needs to be perfect.
     */
    public boolean checkMatch(Container container, int startX, int startY) {
        for (int gridY = 0; gridY < GunBenchMenu.GRID_HEIGHT; ++gridY) {
            for (int gridX = 0; gridX < GunBenchMenu.GRID_WIDTH; ++gridX) {
                int recipeX = gridX - startX;
                int recipeY = gridY - startY;
                Ingredient requiredIngredient = Ingredient.EMPTY;

                if (recipeX >= 0 && recipeY >= 0 && recipeX < this.width && recipeY < this.height) {
                    requiredIngredient = this.recipeItems.get(recipeX + recipeY * this.width);
                }

                if (!requiredIngredient.test(container.getItem(gridX + gridY * GunBenchMenu.GRID_WIDTH))) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(Container pContainer) {
        // The grid + blueprint slots = 13 items
        NonNullList<ItemStack> remaining = NonNullList.withSize(pContainer.getContainerSize(), ItemStack.EMPTY);

        // IMPORTANT: The blueprint is not consumed, so we return it.
        remaining.set(GunBenchMenu.BLUEPRINT_SLOT_INDEX, pContainer.getItem(GunBenchMenu.BLUEPRINT_SLOT_INDEX).copy());

        // For all other slots, we can check for container items (like buckets)
        // For simple recipes, this loop is sufficient.
        for (int i = 0; i < GunBenchMenu.GRID_SIZE; ++i) {
            ItemStack item = pContainer.getItem(i);
            if (item.hasCraftingRemainingItem()) {
                remaining.set(i, item.getCraftingRemainingItem());
            }
        }
        return remaining;
    }

    public boolean isPartialMatchAt(Container container, int startX, int startY) {
        boolean anyItemPlaced = false;
        for (int gridY = 0; gridY < GunBenchMenu.GRID_HEIGHT; ++gridY) {
            for (int gridX = 0; gridX < GunBenchMenu.GRID_WIDTH; ++gridX) {
                ItemStack stackInGrid = container.getItem(gridX + gridY * GunBenchMenu.GRID_WIDTH);
                if (stackInGrid.isEmpty()) {
                    continue; // Ignore empty slots for a partial match
                }
                anyItemPlaced = true;

                int recipeX = gridX - startX;
                int recipeY = gridY - startY;

                // If the item in the grid is outside the recipe's bounds for this offset, it's a mismatch.
                if (recipeX < 0 || recipeY < 0 || recipeX >= this.width || recipeY >= this.height) {
                    return false;
                }

                Ingredient requiredIngredient = this.recipeItems.get(recipeX + recipeY * this.width);

                // If the recipe expects this spot to be empty, but there's an item, it's a mismatch.
                if (requiredIngredient.isEmpty()) {
                    return false;
                }

                // If the item in the grid doesn't match the required ingredient, it's a mismatch.
                if (!requiredIngredient.test(stackInGrid)) {
                    return false;
                }
            }
        }
        // A partial match is only valid if at least one item corresponding to the recipe has been placed.
        return anyItemPlaced;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return output.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= this.width && height >= this.height;
    }

    @Override
    public ItemStack getResultItem(@NotNull RegistryAccess registryAccess) {
        return output.copy();
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Serializer.INSTANCE;
    }

    @Override
    public RecipeType<?> getType() {
        return Type.INSTANCE;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return recipeItems;
    }

    public Ingredient getBlueprint() {
        return blueprint;
    }

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public static class Type implements RecipeType<GunBenchRecipe> {
        public static final Type INSTANCE = new Type();
        public static final String ID = "gun_bench";
    }

    public static class Serializer implements RecipeSerializer<GunBenchRecipe> {
        public static final Serializer INSTANCE = new Serializer();
        public static final ResourceLocation ID = new ResourceLocation("scguns", "gun_bench");

        private static final int MAX_WIDTH = 4;
        private static final int MAX_HEIGHT = 3;

        @Override
        public GunBenchRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            Map<String, Ingredient> map = keyFromJson(GsonHelper.getAsJsonObject(json, "key"));
            String[] astring = shrink(patternFromJson(GsonHelper.getAsJsonArray(json, "pattern")));
            int width = astring.length > 0 ? astring[0].length() : 0;
            int height = astring.length;
            NonNullList<Ingredient> ingredients = dissolvePattern(astring, map, width, height);

            ItemStack output = ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"));

            Ingredient blueprint = Ingredient.EMPTY;
            if (json.has("blueprint")) {
                blueprint = Ingredient.fromJson(json.get("blueprint"));
            }

            return new GunBenchRecipe(recipeId, width, height, output, ingredients, blueprint);
        }

        @Override
        public GunBenchRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buffer) {
            int width = buffer.readVarInt();
            int height = buffer.readVarInt();
            NonNullList<Ingredient> inputs = NonNullList.withSize(width * height, Ingredient.EMPTY);

            for (int i = 0; i < inputs.size(); i++) {
                inputs.set(i, Ingredient.fromNetwork(buffer));
            }

            Ingredient blueprint = Ingredient.fromNetwork(buffer);
            ItemStack output = buffer.readItem();

            return new GunBenchRecipe(recipeId, width, height, output, inputs, blueprint);
        }

        @Override
        public void toNetwork(@NotNull FriendlyByteBuf buffer, GunBenchRecipe recipe) {
            buffer.writeVarInt(recipe.width);
            buffer.writeVarInt(recipe.height);

            for (Ingredient ing : recipe.getIngredients()) {
                ing.toNetwork(buffer);
            }
            recipe.blueprint.toNetwork(buffer);
            buffer.writeItem(recipe.getResultItem(RegistryAccess.EMPTY));
        }

        private static NonNullList<Ingredient> dissolvePattern(String[] pattern, Map<String, Ingredient> keys, int width, int height) {
            NonNullList<Ingredient> ingredients = NonNullList.withSize(width * height, Ingredient.EMPTY);
            Set<String> set = Sets.newHashSet(keys.keySet());
            set.remove(" ");

            for (int i = 0; i < pattern.length; ++i) {
                for (int j = 0; j < pattern[i].length(); ++j) {
                    String key = pattern[i].substring(j, j + 1);
                    Ingredient ingredient = keys.get(key);
                    if (ingredient == null) {
                        throw new JsonSyntaxException("Pattern references symbol '" + key + "' but it's not defined in the key");
                    }
                    set.remove(key);
                    ingredients.set(j + width * i, ingredient);
                }
            }
            if (!set.isEmpty()) {
                throw new JsonSyntaxException("Key defines symbols that aren't used in pattern: " + set);
            }
            return ingredients;
        }

        private static String[] shrink(String... pattern) {
            int i = Integer.MAX_VALUE;
            int j = 0;
            int k = 0;
            int l = 0;

            for(int i1 = 0; i1 < pattern.length; ++i1) {
                String s = pattern[i1];
                i = Math.min(i, firstNonSpace(s));
                int j1 = lastNonSpace(s);
                j = Math.max(j, j1);
                if (j1 < 0) {
                    if (k == i1) ++k;
                    ++l;
                } else {
                    l = 0;
                }
            }

            if (pattern.length == l) return new String[0];

            String[] astring = new String[pattern.length - l - k];
            for(int k1 = 0; k1 < astring.length; ++k1) {
                astring[k1] = pattern[k1 + k].substring(i, j + 1);
            }
            return astring;
        }

        private static int firstNonSpace(String str) {
            int i;
            for(i = 0; i < str.length() && str.charAt(i) == ' '; ++i) {}
            return i;
        }

        private static int lastNonSpace(String str) {
            int i;
            for(i = str.length() - 1; i >= 0 && str.charAt(i) == ' '; --i) {}
            return i;
        }

        private static String[] patternFromJson(JsonArray jsonArr) {
            String[] strings = new String[jsonArr.size()];
            if (strings.length > MAX_HEIGHT) {
                throw new JsonSyntaxException("Invalid pattern: too many rows, " + MAX_HEIGHT + " is maximum");
            } else if (strings.length == 0) {
                throw new JsonSyntaxException("Invalid pattern: empty pattern not allowed");
            } else {
                for(int i = 0; i < strings.length; ++i) {
                    String s = GsonHelper.convertToString(jsonArr.get(i), "pattern[" + i + "]");
                    if (s.length() > MAX_WIDTH) {
                        throw new JsonSyntaxException("Invalid pattern: too many columns, " + MAX_WIDTH + " is maximum");
                    }
                    if (i > 0 && strings[0].length() != s.length()) {
                        throw new JsonSyntaxException("Invalid pattern: each row must be the same width");
                    }
                    strings[i] = s;
                }
                return strings;
            }
        }

        private static Map<String, Ingredient> keyFromJson(JsonObject json) {
            Map<String, Ingredient> map = Maps.newHashMap();
            for(Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if (entry.getKey().length() != 1) {
                    throw new JsonSyntaxException("Invalid key entry: '" + entry.getKey() + "' is an invalid symbol (must be 1 character only).");
                }
                if (" ".equals(entry.getKey())) {
                    throw new JsonSyntaxException("Invalid key entry: ' ' is a reserved symbol.");
                }
                map.put(entry.getKey(), Ingredient.fromJson(entry.getValue()));
            }
            map.put(" ", Ingredient.EMPTY);
            return map;
        }
    }
}
