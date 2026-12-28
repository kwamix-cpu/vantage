package vantage.combat;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;
import static org.junit.jupiter.api.Assertions.*;

/** Attack damage adds up the way the game does it. */
class DamageTotalTest {
    private static AttributeModifier mod(double amount, AttributeModifier.Operation how) { return new AttributeModifier(null, amount, how); }

    @Test void aFistIsOne() { assertEquals(1, DamageEstimate.total(1, List.of())); }

    @Test void aDiamondSwordIsSevenAndStrengthAddsToIt() {
        assertEquals(7, DamageEstimate.total(1, List.of(mod(6, ADD_VALUE))));
        assertEquals(13, DamageEstimate.total(1, List.of(mod(6, ADD_VALUE), mod(6, ADD_VALUE))));
    }

    @Test void sharesComeAfterTheSumWhateverTheOrder() {
        assertEquals(16.5, DamageEstimate.total(1, List.of(mod(0.1, ADD_MULTIPLIED_TOTAL), mod(0.5, ADD_MULTIPLIED_BASE), mod(9, ADD_VALUE))), 1e-9);
    }

    @Test void weaknessNeverGoesBelowNothing() { assertEquals(0, DamageEstimate.total(1, List.of(mod(-4, ADD_VALUE)))); }
}
