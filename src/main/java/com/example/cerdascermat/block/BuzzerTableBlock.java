package com.example.cerdascermat.block;

import com.example.cerdascermat.net.ModNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Meja dengan tombol rebutan di atasnya. Klik kanan = tekan tombol: pemain yang menekan lebih dulu
 * (dan merupakan peserta) mendapat kesempatan menjawab. Tombol menyala hijau sebentar setelah ditekan.
 */
public class BuzzerTableBlock extends Block {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final int RESET_TICKS = 30;

	private static final VoxelShape SHAPE = Shapes.or(
			Block.box(0, 13, 0, 16, 16, 16),
			Block.box(1, 0, 1, 3, 13, 3),
			Block.box(13, 0, 1, 15, 13, 3),
			Block.box(1, 0, 13, 3, 13, 15),
			Block.box(13, 0, 13, 15, 13, 15),
			Block.box(5, 16, 5, 11, 17, 11));

	public BuzzerTableBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			if (ModNetworking.buzz(serverLevel.getServer(), serverPlayer)) {
				serverLevel.setBlock(pos, state.setValue(POWERED, true), 3);
				serverLevel.scheduleTick(pos, this, RESET_TICKS);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(POWERED)) level.setBlock(pos, state.setValue(POWERED, false), 3);
	}
}
