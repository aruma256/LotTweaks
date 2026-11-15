package com.github.aruma256.lottweaks.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SelectionBoxRenderer {

	// Outline expansion to prevent z-fighting with block faces
	private static final double OUTLINE_GROW_FACTOR = 0.0020000000949949026D / 2;

	// Selection box outline color (red)
	private static final float OUTLINE_RED = 1.0F;
	private static final float OUTLINE_GREEN = 0.0F;
	private static final float OUTLINE_BLUE = 0.0F;
	private static final float OUTLINE_ALPHA = 0.4F;

	private static final VoxelShape CUBE = Shapes.box(
		-OUTLINE_GROW_FACTOR, -OUTLINE_GROW_FACTOR, -OUTLINE_GROW_FACTOR,
		1 + OUTLINE_GROW_FACTOR, 1 + OUTLINE_GROW_FACTOR, 1 + OUTLINE_GROW_FACTOR
	);

	private SelectionBoxRenderer() {}

	/** @return whether the box was drawn */
	public static boolean render(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, Vec3 cameraPos, BlockPos blockPos) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || !mc.level.getWorldBorder().isWithinBounds(blockPos)) {
			return false;
		}

		float lineWidth = mc.getWindow().getAppropriateLineWidth();

		poseStack.pushPose();
		poseStack.translate(blockPos.getX() - cameraPos.x, blockPos.getY() - cameraPos.y, blockPos.getZ() - cameraPos.z);
		submitNodeCollector.submitShapeOutline(
			poseStack,
			CUBE,
			RenderTypes.lines(),
			ARGB.colorFromFloat(OUTLINE_ALPHA, OUTLINE_RED, OUTLINE_GREEN, OUTLINE_BLUE),
			lineWidth,
			false
		);
		poseStack.popPose();

		return true;
	}

}
