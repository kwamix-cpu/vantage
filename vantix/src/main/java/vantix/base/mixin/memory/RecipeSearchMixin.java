package vantix.base.mixin.memory;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.client.multiplayer.SessionSearchTrees;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Prepares the recipe book's search when something is searched for in it. The game does so when joining a world and
 * again for each recipe that's unlocked, by making the tooltip of everything that can be made.
 */
@Mixin(SessionSearchTrees.class)
abstract class RecipeSearchMixin {
    @Unique private Runnable vantix$prepare;

    @WrapMethod(method = "updateRecipes")
    private void vantix$later(ClientRecipeBook book, Level world, Operation<Void> prepare) {
        vantix$prepare = () -> prepare.call(book, world);
    }

    @WrapMethod(method = "recipes")
    private SearchTree<RecipeCollection> vantix$now(Operation<SearchTree<RecipeCollection>> search) {
        Runnable prepare = vantix$prepare;
        if (prepare != null) {
            vantix$prepare = null;
            prepare.run();
        }
        return search.call();
    }
}
