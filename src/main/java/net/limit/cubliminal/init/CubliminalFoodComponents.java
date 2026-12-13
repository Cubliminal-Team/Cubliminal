package net.limit.cubliminal.init;

import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.sound.SoundEvents;

public class CubliminalFoodComponents {
    public static final FoodComponent ALMOND_WATER = new FoodComponent.Builder().alwaysEdible().nutrition(11).saturationModifier(1.0f).build();

    public static final ConsumableComponent ALMOND_WATER_COMPONENT = ConsumableComponents.drink().consumeSeconds(2.0F)
            .sound(SoundEvents.ITEM_HONEY_BOTTLE_DRINK).consumeEffect(new ApplyEffectsConsumeEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 60, 0), 0.33f)).build();

    public static final FoodComponent CHOCOLATE_BAR = new FoodComponent.Builder().nutrition(5).saturationModifier(0.5f).build();

    public static final FoodComponent CANDY = new FoodComponent.Builder().nutrition(3).saturationModifier(0.35f).build();

    public static final ConsumableComponent CANDY_COMPONENT = ConsumableComponents.food().consumeSeconds(0.8f).build();
}
