package dev.skyliners;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.skyliners.airframe.AirframeLayout;
import dev.skyliners.airframe.FreighterLayout;
import dev.skyliners.airframe.Layout;
import dev.skyliners.airframe.RocketLayout;
import dev.skyliners.airframe.ZeppelinLayout;
import dev.skyliners.airframe.ZeppelinOptions;
import dev.skyliners.airframe.ZeppelinSize;
import dev.skyliners.block.AirlockDoorBlock;
import dev.skyliners.block.AirlockPanelBlock;
import dev.skyliners.block.AirstairBlockEntity;
import dev.skyliners.block.AirstairButtonBlock;
import dev.skyliners.block.AirstairCallButtonBlock;
import dev.skyliners.block.AirstairControllerBlock;
import dev.skyliners.block.AirstairStepBlock;
import dev.skyliners.block.AisleCarpetBlock;
import dev.skyliners.block.AnnouncementPanelBlock;
import dev.skyliners.block.AnnouncementPanelBlockEntity;
import dev.skyliners.block.AtisScreenBlock;
import dev.skyliners.block.AtisScreenBlockEntity;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.AutopilotScreenBlockEntity;
import dev.skyliners.block.AwningBlock;
import dev.skyliners.block.BallMatBlock;
import dev.skyliners.block.BallPitBlock;
import dev.skyliners.block.BallRackBlock;
import dev.skyliners.block.BallastValveBlock;
import dev.skyliners.block.BallastValveBlockEntity;
import dev.skyliners.block.BannerCleatBlock;
import dev.skyliners.block.BannerCleatBlockEntity;
import dev.skyliners.block.BarCounterBlock;
import dev.skyliners.block.BarStoolBlock;
import dev.skyliners.block.BeanBagBlock;
import dev.skyliners.block.BoardingStairsBlockEntity;
import dev.skyliners.block.BoardingStairsButtonBlock;
import dev.skyliners.block.BoostButtonBlock;
import dev.skyliners.block.BoostButtonBlockEntity;
import dev.skyliners.block.Brightness;
import dev.skyliners.block.BubbleLevelBlock;
import dev.skyliners.block.BubbleLevelBlockEntity;
import dev.skyliners.block.BulkheadSignBlock;
import dev.skyliners.block.BunkBlock;
import dev.skyliners.block.BurnerLeverBlock;
import dev.skyliners.block.CabinArchBlock;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.CabinControlBlockEntity;
import dev.skyliners.block.CabinLightBlock;
import dev.skyliners.block.CabinLightsBlock;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.CabinStairsBlock;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.CabinWindowShellBlock;
import dev.skyliners.block.CanopyLiningBlock;
import dev.skyliners.block.CanopyLiningBlockEntity;
import dev.skyliners.block.CargoCrateBlock;
import dev.skyliners.block.CargoCrateBlockEntity;
import dev.skyliners.block.CargoFloorBlock;
import dev.skyliners.block.CargoNetBlock;
import dev.skyliners.block.CarrierLeverBlock;
import dev.skyliners.block.CheckInDeskBlock;
import dev.skyliners.block.ClimbingRopeBlock;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.CoffeeMachineBlockEntity;
import dev.skyliners.block.CraneWinchBlock;
import dev.skyliners.block.CraneWinchBlockEntity;
import dev.skyliners.block.CockpitDoorBlock;
import dev.skyliners.block.CockpitDoorBlockEntity;
import dev.skyliners.block.CockpitGlassBlock;
import dev.skyliners.block.CrewLockerBlock;
import dev.skyliners.block.CrewLockerBlockEntity;
import dev.skyliners.block.CurtainBlock;
import dev.skyliners.block.DeckClampBlock;
import dev.skyliners.block.CrossbowRackBlock;
import dev.skyliners.block.CrossbowRackBlockEntity;
import dev.skyliners.block.DeckLineBlock;
import dev.skyliners.block.DeckClampBlockEntity;
import dev.skyliners.block.DiscoBallBlock;
import dev.skyliners.block.DiscoBallBlockEntity;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.DoorButtonBlock;
import dev.skyliners.block.DropBayBlock;
import dev.skyliners.block.DropBayBlockEntity;
import dev.skyliners.block.DropBayMenu;
import dev.skyliners.block.DropReleaseBlock;
import dev.skyliners.block.DropReleaseBlockEntity;
import dev.skyliners.block.DutyFreeCounterBlock;
import dev.skyliners.block.EngineCoreBlock;
import dev.skyliners.block.EngineCoreBlockEntity;
import dev.skyliners.block.DeckRobotBlock;
import dev.skyliners.block.DeckRobotBlockEntity;
import dev.skyliners.block.DimmingGlassBlock;
import dev.skyliners.block.EngineGrilleBlock;
import dev.skyliners.block.ExitSignBlock;
import dev.skyliners.block.FairingBlock;
import dev.skyliners.block.FlagHalyardBlock;
import dev.skyliners.block.FlagHalyardBlockEntity;
import dev.skyliners.block.FlagstaffBlock;
import dev.skyliners.block.FlankScreenBlock;
import dev.skyliners.block.FlatOvalWindowBlock;
import dev.skyliners.block.FlatSmallOvalWindowBlock;
import dev.skyliners.block.FlatPortholeBlock;
import dev.skyliners.block.FloodlightBlock;
import dev.skyliners.block.FloorLightBlock;
import dev.skyliners.block.FrankingMachineBlock;
import dev.skyliners.block.FloodlightBlockEntity;
import dev.skyliners.block.FlightDisplayBlock;
import dev.skyliners.block.FlightDisplayBlockEntity;
import dev.skyliners.block.FlightMapBlock;
import dev.skyliners.block.FlightMapBlockEntity;
import dev.skyliners.block.FlightStripBoardBlock;
import dev.skyliners.block.FlightStripBoardBlockEntity;
import dev.skyliners.block.FloorHatchBlock;
import dev.skyliners.block.FogMachineBlock;
import dev.skyliners.block.FogMachineBlockEntity;
import dev.skyliners.block.GalleyBlock;
import dev.skyliners.block.GalleyFridgeBlock;
import dev.skyliners.block.GalleyFridgeBlockEntity;
import dev.skyliners.block.GalleyOvenBlock;
import dev.skyliners.block.GalleyOvenBlockEntity;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.GalleyUnitBlockEntity;
import dev.skyliners.block.GardenBedBlock;
import dev.skyliners.block.GearBayBlock;
import dev.skyliners.block.GearBayBlockEntity;
import dev.skyliners.block.GearLeverBlock;
import dev.skyliners.block.GearLeverBlockEntity;
import dev.skyliners.block.LaserSwitchBlock;
import dev.skyliners.block.LaserSwitchBlockEntity;
import dev.skyliners.block.LaserTurretBlock;
import dev.skyliners.block.LaserTurretBlockEntity;
import dev.skyliners.block.GiantRubberDuckBlock;
import dev.skyliners.block.GiantRubberDuckBlockEntity;
import dev.skyliners.block.GirderDecorBlock;
import dev.skyliners.block.GlassBackboardBlock;
import dev.skyliners.block.GrowLightBlock;
import dev.skyliners.block.GymBenchBlock;
import dev.skyliners.block.GymFloorBlock;
import dev.skyliners.block.GymMatBlock;
import dev.skyliners.block.GymRingsBlock;
import dev.skyliners.block.HaloLightBlock;
import dev.skyliners.block.HandsetBlock;
import dev.skyliners.block.HideAndSeekButtonBlock;
import dev.skyliners.block.HoopBlock;
import dev.skyliners.block.HullPanelBlock;
import dev.skyliners.block.HullRelayBlock;
import dev.skyliners.block.HabitatFloorBlock;
import dev.skyliners.block.HabitatGlassBlock;
import dev.skyliners.block.HabitatHatchBlock;
import dev.skyliners.block.HabitatHatchBlockEntity;
import dev.skyliners.block.LabInstrumentBlock;
import dev.skyliners.block.BioreactorBlock;
import dev.skyliners.block.LabGrowerBlock;
import dev.skyliners.block.LabPartitionBlock;
import dev.skyliners.block.LabPipeBlock;
import dev.skyliners.block.LaunchPadBlockEntity;
import dev.skyliners.block.LaunchPadGrateBlock;
import dev.skyliners.block.LaunchPadHubBlock;
import dev.skyliners.block.LegBayBlock;
import dev.skyliners.block.LegBayBlockEntity;
import dev.skyliners.block.LiftFloorBlock;
import dev.skyliners.block.OrreryBlock;
import dev.skyliners.block.OrreryBlockEntity;
import dev.skyliners.block.RampButtonBlock;
import dev.skyliners.block.RampDeckBlock;
import dev.skyliners.block.RampPlateBlock;
import dev.skyliners.block.RampPanelBlock;
import dev.skyliners.block.RampPanelBlockEntity;
import dev.skyliners.block.SampleCentrifugeBlock;
import dev.skyliners.block.InstrumentPanelBlock;
import dev.skyliners.block.IrrigationValveBlock;
import dev.skyliners.block.JetBridgeBlock;
import dev.skyliners.block.JetBridgeBlockEntity;
import dev.skyliners.block.JumpLightBlock;
import dev.skyliners.block.JumpSwitchBlock;
import dev.skyliners.block.LandingTargetBlock;
import dev.skyliners.block.LandingTargetBlockEntity;
import dev.skyliners.block.LiveryBoardBlock;
import dev.skyliners.block.LiveryBoardBlockEntity;
import dev.skyliners.block.LiverySelectorBlock;
import dev.skyliners.block.LiverySelectorBlockEntity;
import dev.skyliners.block.LookoutGlassBlock;
import dev.skyliners.block.LooseRivetBlock;
import dev.skyliners.block.MailSackBlock;
import dev.skyliners.block.LookoutGlassBlockEntity;
import dev.skyliners.block.LavIceBlock;
import dev.skyliners.block.LavatoryBasinBlock;
import dev.skyliners.block.LiftBoardBlock;
import dev.skyliners.block.LiftBoardBlockEntity;
import dev.skyliners.block.LiftCallButtonBlock;
import dev.skyliners.block.LiftCallButtonBlockEntity;
import dev.skyliners.block.LiftDoorBlock;
import dev.skyliners.block.LiftDoorBlockEntity;
import dev.skyliners.block.LiftMachineBlock;
import dev.skyliners.block.LiftMachineBlockEntity;
import dev.skyliners.block.LedConsoleBlock;
import dev.skyliners.block.LedConsoleBlockEntity;
import dev.skyliners.block.LedPanelBlock;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.LedStripBlock;
import dev.skyliners.block.LedStripLineBlock;
import dev.skyliners.block.LiftPanelBlock;
import dev.skyliners.block.LiftPanelBlockEntity;
import dev.skyliners.block.LightCableBlock;
import dev.skyliners.block.LightStripBlock;
import dev.skyliners.block.LinedShellBlock;
import dev.skyliners.block.LinkedControlBlockEntity;
import dev.skyliners.block.MotionSensorBlock;
import dev.skyliners.block.NavLightBlock;
import dev.skyliners.block.NavLightBlockEntity;
import dev.skyliners.block.OvalWindowBlock;
import dev.skyliners.block.OverheadBinBlock;
import dev.skyliners.block.OverheadBinBlockEntity;
import dev.skyliners.block.OverheadWcSignBlock;
import dev.skyliners.block.OverheadWcSignBlockEntity;
import dev.skyliners.block.PalletRackBlock;
import dev.skyliners.block.PaperPlaneBoxBlock;
import dev.skyliners.block.ParcelScannerBlock;
import dev.skyliners.block.ParachuteRackBlock;
import dev.skyliners.block.ParkingBrakeBlock;
import dev.skyliners.block.PassengerScreenBlock;
import dev.skyliners.block.PassengerScreenBlockEntity;
import dev.skyliners.block.PendantLightBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.ParkedPanelBlock;
import dev.skyliners.block.PlugDoorBlock;
import dev.skyliners.block.PlugDoorBlockEntity;
import dev.skyliners.block.PoolCopingBlock;
import dev.skyliners.block.PoolMosaicBlock;
import dev.skyliners.block.PoolStepsBlock;
import dev.skyliners.block.PortholeBlock;
import dev.skyliners.block.PropellerBlock;
import dev.skyliners.block.PropellerBlockEntity;
import dev.skyliners.block.RadioBlockEntity;
import dev.skyliners.block.RobotBartenderBlock;
import dev.skyliners.block.RobotBartenderBlockEntity;
import dev.skyliners.block.RocketAbortHandleBlock;
import dev.skyliners.block.RocketBoostButtonBlock;
import dev.skyliners.block.RocketControlBlockEntity;
import dev.skyliners.block.RocketFinish;
import dev.skyliners.block.RocketFloorBlock;
import dev.skyliners.block.RocketLaunchKeyBlock;
import dev.skyliners.block.RocketLinedCoverBlock;
import dev.skyliners.block.RocketLiningPanelBlock;
import dev.skyliners.block.RocketModeKnobBlock;
import dev.skyliners.block.RocketStabilitySwitchBlock;
import dev.skyliners.block.RocketStairsBlockEntity;
import dev.skyliners.block.RocketStairsButtonBlock;
import dev.skyliners.block.RubberDuckBlock;
import dev.skyliners.block.RubberDuckBlockEntity;
import dev.skyliners.block.RoverBayBlockEntity;
import dev.skyliners.block.RoverHatchBlock;
import dev.skyliners.block.RoverPanelBlock;
import dev.skyliners.block.RoverPanelBlockEntity;
import dev.skyliners.block.RoverPlatformBlock;
import dev.skyliners.block.RungLadderBlock;
import dev.skyliners.block.ScoreboardBlock;
import dev.skyliners.block.ScoreboardBlockEntity;
import dev.skyliners.block.ScreenStandBlock;
import dev.skyliners.block.SearchlightBlock;
import dev.skyliners.block.SearchlightBlockEntity;
import dev.skyliners.block.SearchlightHandleBlock;
import dev.skyliners.block.SearchlightHandleBlockEntity;
import dev.skyliners.block.SeatConsoleBlock;
import dev.skyliners.block.SeatbeltSignBlock;
import dev.skyliners.block.SeatbeltSwitchBlock;
import dev.skyliners.block.SeatbeltSwitchBlockEntity;
import dev.skyliners.block.SecretBookshelfBlock;
import dev.skyliners.block.SecretPanelBlock;
import dev.skyliners.block.SelfDestructButtonBlock;
import dev.skyliners.block.SelfDestructButtonBlockEntity;
import dev.skyliners.block.ShaftDecorBlock;
import dev.skyliners.block.ShelfUnitBlock;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.SmallOvalWindowBlock;
import dev.skyliners.block.SpaceRockBlock;
import dev.skyliners.block.SignalFlareBlock;
import dev.skyliners.block.SignalFlareBlockEntity;
import dev.skyliners.block.SlideControlBlock;
import dev.skyliners.block.SlideControlBlockEntity;
import dev.skyliners.block.SlideStepBlock;
import dev.skyliners.block.SnackMachineBlock;
import dev.skyliners.block.SpacePoster;
import dev.skyliners.block.SpacePosterBlock;
import dev.skyliners.block.SpringboardBlock;
import dev.skyliners.block.SprinklerBlock;
import dev.skyliners.block.SprinklerBlockEntity;
import dev.skyliners.block.SteelGirderBlock;
import dev.skyliners.block.SuitcaseBlock;
import dev.skyliners.block.SuitcaseBlockEntity;
import dev.skyliners.block.SunLoungerBlock;
import dev.skyliners.block.SurfacePanelBlock;
import dev.skyliners.block.TailCameraDisplayBlock;
import dev.skyliners.block.TailCameraDisplayBlockEntity;
import dev.skyliners.block.ThrustLeverBlock;
import dev.skyliners.block.ThrustLeverBlockEntity;
import dev.skyliners.block.ThrustRelayBlock;
import dev.skyliners.block.TikiTorchBlock;
import dev.skyliners.block.TillerBlock;
import dev.skyliners.block.TowerRadarBlock;
import dev.skyliners.block.TowerRadarBlockEntity;
import dev.skyliners.block.TowerRadioBlock;
import dev.skyliners.block.TransponderBlock;
import dev.skyliners.block.TransponderBlockEntity;
import dev.skyliners.block.TropicalPieceBlock;
import dev.skyliners.block.UldContainerBlock;
import dev.skyliners.block.VacuumToiletBlock;
import dev.skyliners.block.WallLightBlock;
import dev.skyliners.block.WaveMachineBlock;
import dev.skyliners.block.WaveMachineBlockEntity;
import dev.skyliners.block.WcSignBlock;
import dev.skyliners.block.WcSignBlockEntity;
import dev.skyliners.block.WindSockBlock;
import dev.skyliners.block.WindSockBlockEntity;
import dev.skyliners.block.WindowDimmerBlock;
import dev.skyliners.block.WindowDimmerBlockEntity;
import dev.skyliners.block.WindowShadesBlock;
import dev.skyliners.block.CockpitDisplayBlock;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.EngineRepeaterBlock;
import dev.skyliners.block.EngineRepeaterBlockEntity;
import dev.skyliners.block.HelmBlock;
import dev.skyliners.block.HelmBlockEntity;
import dev.skyliners.block.HornCordBlock;
import dev.skyliners.block.PictureBoardBlock;
import dev.skyliners.block.PictureBoardBlockEntity;
import dev.skyliners.block.SecretHatchBlock;
import dev.skyliners.block.ShipsPlaqueBlock;
import dev.skyliners.block.ShipsPlaqueBlockEntity;
import dev.skyliners.block.SkywritingBoardBlock;
import dev.skyliners.block.SkywritingBoardBlockEntity;
import dev.skyliners.block.SouvenirModelBlock;
import dev.skyliners.block.SpeakerBlock;
import dev.skyliners.block.TechnoDeckBlock;
import dev.skyliners.block.TechnoDeckBlockEntity;
import dev.skyliners.block.CocktailTableBlock;
import dev.skyliners.block.DomeLimitBlock;
import dev.skyliners.block.DrinkTapBlock;
import dev.skyliners.block.NeonSignBlock;
import dev.skyliners.block.TelegraphBlock;
import dev.skyliners.block.TrimWinchBlock;
import dev.skyliners.block.TrimWinchBlockEntity;
import dev.skyliners.bowling.BallReturnBlock;
import dev.skyliners.bowling.BowlingBall;
import dev.skyliners.bowling.BowlingBallItem;
import dev.skyliners.bowling.BowlingLaneBlock;
import dev.skyliners.bowling.BowlingPinBlock;
import dev.skyliners.cabin.Passengers;
import dev.skyliners.christening.ChristeningBottleItem;
import dev.skyliners.club.BandstandBlock;
import dev.skyliners.club.BandstandBlockEntity;
import dev.skyliners.entity.Basketball;
import dev.skyliners.entity.BlueIceChunk;
import dev.skyliners.entity.CraneHook;
import dev.skyliners.entity.FallingCrate;
import dev.skyliners.entity.LiftCar;
import dev.skyliners.entity.PaperPlane;
import dev.skyliners.entity.Rover;
import dev.skyliners.entity.SlideRide;
import dev.skyliners.entity.Spookie;
import dev.skyliners.entity.Tardigrade;
import dev.skyliners.entity.Trolley;
import dev.skyliners.exterior.ExhaustVentBlock;
import dev.skyliners.exterior.HullFittingBlock;
import dev.skyliners.exterior.HullFittings;
import dev.skyliners.exterior.SatelliteDishBlock;
import dev.skyliners.exterior.SatelliteDishBlockEntity;
import dev.skyliners.item.AirframeBlueprintItem;
import dev.skyliners.item.BasketballItem;
import dev.skyliners.item.BoardingPassItem;
import dev.skyliners.item.CoffeeItem;
import dev.skyliners.item.ControlTowerBlueprintItem;
import dev.skyliners.item.LaserCrossbowItem;
import dev.skyliners.item.LightFittingItem;
import dev.skyliners.item.LaunchPadBlueprintItem;
import dev.skyliners.item.RocketBlueprintItem;
import dev.skyliners.item.RunwayBlueprintItem;
import dev.skyliners.item.LaserPointerItem;
import dev.skyliners.item.MailSackItem;
import dev.skyliners.item.MocktailItem;
import dev.skyliners.item.OvalWindowItem;
import dev.skyliners.item.PaperPlaneItem;
import dev.skyliners.item.ParachuteItem;
import dev.skyliners.item.PilotCapItem;
import dev.skyliners.item.PilotHelmetItem;
import dev.skyliners.item.RoverRemoteItem;
import dev.skyliners.item.SpaceHelmetItem;
import dev.skyliners.item.SpacePosterItem;
import dev.skyliners.item.TrolleyItem;
import dev.skyliners.beam.BeamPadBlock;
import dev.skyliners.beam.BeamPadBlockEntity;
import dev.skyliners.beam.TractorBeamBlock;
import dev.skyliners.beam.TractorBeamBlockEntity;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.console.ConsoleBlock;
import dev.skyliners.console.ConsoleBlockEntity;
import dev.skyliners.console.ConsoleKind;
import dev.skyliners.engineering.BreakerBoardBlock;
import dev.skyliners.engineering.BreakerBoardBlockEntity;
import dev.skyliners.engineering.CoolantValveBlock;
import dev.skyliners.engineering.CoolantValveBlockEntity;
import dev.skyliners.engineering.JumpDriveBlock;
import dev.skyliners.engineering.JumpDriveBlockEntity;
import dev.skyliners.floorwindow.FloorWindowBlock;
import dev.skyliners.floorwindow.FloorWindowBlockEntity;
import dev.skyliners.floorwindow.FloorWindowItem;
import dev.skyliners.floorwindow.FloorWindowPanelBlock;
import dev.skyliners.spookie.SpookieHammockBlock;
import dev.skyliners.spookie.SpookieHammockBlockEntity;
import dev.skyliners.stickers.StickerMapBlock;
import dev.skyliners.stickers.StickerMapBlockEntity;
import dev.skyliners.turret.CannonRocket;
import dev.skyliners.turret.LaserCannonBlock;
import dev.skyliners.turret.LaserCannonBlockEntity;
import dev.skyliners.repairs.FaultPanelBlock;
import dev.skyliners.repairs.FaultPanelBlockEntity;
import dev.skyliners.repairs.RepairBoardBlock;
import dev.skyliners.repairs.RepairBoardBlockEntity;
import dev.skyliners.zerog.GravitySwitchBlock;
import dev.skyliners.zerog.GravitySwitchBlockEntity;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SkylinersRegistry {
    private static final float ONLY_EVER_PLACED = Float.MAX_VALUE;
    private static final int CONSOLE_GLOW = 10;
    private static final float AIRLINER_MODEL_MIDDLE = 7;
    private static final float ZEPPELIN_MODEL_MIDDLE = 8;
    private static final int MAGMA_ROCK_LIGHT = 7;
    private static final float ROCKET_MODEL_MIDDLE = 8;
    private static final float FREIGHTER_MODEL_MIDDLE = 7;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Skyliners.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Skyliners.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Skyliners.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Skyliners.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Skyliners.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Skyliners.MOD_ID);
    private static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Skyliners.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, Skyliners.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Skyliners.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, Skyliners.MOD_ID);
    private static final int STARLIGHT_GLOW = 10;
    private static final int PRESSED_GLOW = 7;
    private static final int ARMED_GLOW = 9;
    private static final int SENSOR_GLOW = 4;
    private static final int HULL_FLOODLIGHT_GLOW = 15;
    private static final int LIGHT_BAND_GLOW = 12;
    private static final int DOME_LIGHT_GLOW = 12;
    private static final int LIGHT_STRIP_GLOW = 10;

    public static final DeferredHolder<SoundEvent, SoundEvent> ENGINE_SOUND = sound("engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_V1 = sound("callout_v1");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_ROTATE = sound("callout_rotate");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_POSITIVE_RATE = sound("callout_positive_rate");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_100 = sound("callout_100");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_50 = sound("callout_50");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_40 = sound("callout_40");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_30 = sound("callout_30");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_20 = sound("callout_20");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_10 = sound("callout_10");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_RETARD = sound("callout_retard");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_BANK_ANGLE = sound("callout_bank_angle");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_PULL_UP = sound("callout_pull_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_WELCOME = sound("announcement_welcome");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_TAKEOFF = sound("announcement_takeoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_TURBULENCE = sound("announcement_turbulence");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_SNACKS = sound("announcement_snacks");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_WINDOW = sound("announcement_window");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_PLAYTIME = sound("announcement_playtime");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_SLEEP = sound("announcement_sleep");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_LANDING = sound("announcement_landing");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_ARRIVAL = sound("announcement_arrival");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_ARRIVAL_ROCKET = sound("announcement_arrival_rocket");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_SPACE = sound("announcement_space");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_GRAVITY = sound("announcement_gravity");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_METEORS = sound("announcement_meteors");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_ASTEROIDS = sound("announcement_asteroids");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_FLARE = sound("announcement_flare");
    public static final DeferredHolder<SoundEvent, SoundEvent> ANNOUNCEMENT_ALL_CLEAR = sound("announcement_all_clear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_LIGHT = sound("space_light");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_HEAVY = sound("space_heavy");
    public static final DeferredHolder<SoundEvent, SoundEvent> PA_CHIME = sound("pa_chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADIO_CRACKLE = sound("radio_crackle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CLEARED_FOR_TAKEOFF = sound("atc_cleared_for_takeoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CONTACT_DEPARTURE = sound("atc_contact_departure");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_RADAR_CONTACT = sound("atc_radar_contact");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CLEARED_TO_LAND = sound("atc_cleared_to_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_GO_AROUND = sound("atc_go_around");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_TAXI_TO_GATE = sound("atc_taxi_to_gate");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CONTACT_CENTER = sound("atc_contact_center");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CENTER_CHECK_IN = sound("atc_center_check_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_TRAFFIC_TWO_OCLOCK = sound("atc_traffic_two_oclock");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_TRAFFIC_TEN_OCLOCK = sound("atc_traffic_ten_oclock");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_LIGHT_TURBULENCE = sound("atc_light_turbulence");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_SMOOTH_RIDE = sound("atc_smooth_ride");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_GEESE = sound("atc_geese");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_BALLOON = sound("atc_balloon");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_SKYHOPPER_HELLO = sound("atc_skyhopper_hello");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_CARGO_CLIMB = sound("atc_cargo_climb");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_STATIC_OPEN = sound("atc_static_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ATC_STATIC_CLICKS = sound("atc_static_clicks");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEATBELT_DING = sound("seatbelt_ding");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHADE_MOTOR = sound("shade_motor");
    public static final DeferredHolder<SoundEvent, SoundEvent> TROLLEY_SQUEAK = sound("trolley_squeak");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_BOUNCE = sound("ball_bounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASKET_SWISH = sound("basket_swish");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCOREBOARD_BUZZER = sound("scoreboard_buzzer");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPRINGBOARD_BOING = sound("springboard_boing");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEAR_RETRACT = sound("gear_retract");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEAR_EXTEND = sound("gear_extend");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEAR_HORN = sound("gear_horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_POCKET = sound("air_pocket");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_HISS = sound("laser_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_CHARGE = sound("laser_charge");
    public static final ResourceKey<DamageType> LASER_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "laser"));
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> FLARE_SMOKE = PARTICLES.register(
        "flare_smoke", () -> new ParticleType<ColorParticleOption>(true) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        }
    );
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DOVE = PARTICLES.register("dove", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CONTRAIL = PARTICLES.register("contrail", () -> new SimpleParticleType(true));
    public static final DeferredHolder<SoundEvent, SoundEvent> SELF_DESTRUCT_SIREN = sound("self_destruct_siren");
    public static final DeferredHolder<SoundEvent, SoundEvent> SELF_DESTRUCT_BLAST = sound("self_destruct_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> SELF_DESTRUCT_RUMBLE = sound("self_destruct_rumble");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_FIRE = PARTICLES.register("blast_fire", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_SMOKE = PARTICLES.register("blast_smoke", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_WAVE = PARTICLES.register("blast_wave", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLAST_EMBER = PARTICLES.register("blast_ember", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ROCKET_EXHAUST = PARTICLES.register("rocket_exhaust", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ROCKET_CLOUD = PARTICLES.register("rocket_cloud", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ROCKET_DUST = PARTICLES.register("rocket_dust", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FOG_PUFF = PARTICLES.register("fog_puff", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CANNON_ROCKET_TRAIL =
        PARTICLES.register("cannon_rocket_trail", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CANNON_ROCKET_FLAME =
        PARTICLES.register("cannon_rocket_flame", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CANNON_ROCKET_FIREBALL =
        PARTICLES.register("cannon_rocket_fireball", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CANNON_ROCKET_SOOT =
        PARTICLES.register("cannon_rocket_soot", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLEEP_Z = PARTICLES.register("sleep_z", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPORE = PARTICLES.register("spore", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HYPERSPACE_STREAK =
        PARTICLES.register("hyperspace_streak", () -> new SimpleParticleType(true));

    public static final BlockSetType AIRLINER = BlockSetType.register(new BlockSetType(
        "skyliners_airliner",
        true,
        false,
        false,
        BlockSetType.PressurePlateSensitivity.EVERYTHING,
        SoundType.METAL,
        SoundEvents.IRON_DOOR_CLOSE,
        SoundEvents.IRON_DOOR_OPEN,
        SoundEvents.IRON_TRAPDOOR_CLOSE,
        SoundEvents.IRON_TRAPDOOR_OPEN,
        SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF,
        SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
        SoundEvents.STONE_BUTTON_CLICK_OFF,
        SoundEvents.STONE_BUTTON_CLICK_ON
    ));

    public static final DeferredBlock<HullPanelBlock> AIRFRAME_PANEL = BLOCKS.registerBlock("airframe_panel", HullPanelBlock::new, metal(MapColor.SNOW));
    public static final DeferredBlock<FairingBlock> AIRFRAME_FAIRING = BLOCKS.registerBlock(
        "airframe_fairing", FairingBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredBlock<Block> LIVERY_PANEL = BLOCKS.registerSimpleBlock("livery_panel", metal(MapColor.COLOR_BLUE));
    public static final DeferredBlock<Block> CABIN_FLOOR = BLOCKS.registerSimpleBlock("cabin_floor", metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> ENGINE_INTAKE = BLOCKS.registerSimpleBlock("engine_intake", metal(MapColor.COLOR_BLACK));
    public static final DeferredBlock<CabinLightBlock> CABIN_LIGHT = BLOCKS.registerBlock(
        "cabin_light", CabinLightBlock::new, metal(MapColor.SNOW).lightLevel(state -> CabinLightBlock.light(state, 15)).sound(SoundType.GLASS)
    );
    public static final DeferredBlock<Block> LANDING_GEAR = BLOCKS.registerSimpleBlock("landing_gear", metal(MapColor.METAL));
    public static final DeferredBlock<GearBayBlock> GEAR_BAY = BLOCKS.registerBlock("gear_bay", GearBayBlock::new, metal(MapColor.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearBayBlockEntity>> GEAR_BAY_ENTITY =
        BLOCK_ENTITIES.register("gear_bay", () -> BlockEntityType.Builder.of(GearBayBlockEntity::new, GEAR_BAY.get()).build(null));
    public static final DeferredBlock<LegBayBlock> LEG_BAY = BLOCKS.registerBlock("leg_bay", LegBayBlock::new, metal(MapColor.METAL).noLootTable());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LegBayBlockEntity>> LEG_BAY_ENTITY =
        BLOCK_ENTITIES.register("leg_bay", () -> BlockEntityType.Builder.of(LegBayBlockEntity::new, LEG_BAY.get()).build(null));
    public static final DeferredBlock<Block> LANDING_GEAR_TIRE = BLOCKS.registerSimpleBlock(
        "landing_gear_tire",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F, 3.0F).sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<CabinWindowBlock> CABIN_WINDOW = BLOCKS.registerBlock("cabin_window", CabinWindowBlock::new, glass());
    public static final DeferredBlock<TransparentBlock> COCKPIT_WINDOW = BLOCKS.registerBlock("cockpit_window", TransparentBlock::new, glass());
    public static final DeferredBlock<DoorBlock> AIRLINER_DOOR = BLOCKS.registerBlock(
        "airliner_door",
        properties -> new DoorBlock(AIRLINER, properties),
        metal(MapColor.SNOW).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<PlugDoorBlock> PLUG_DOOR = BLOCKS.registerBlock("plug_door", PlugDoorBlock::new, metal(MapColor.SNOW));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlugDoorBlockEntity>> PLUG_DOOR_ENTITY =
        BLOCK_ENTITIES.register("plug_door", () -> BlockEntityType.Builder.of(PlugDoorBlockEntity::new, PLUG_DOOR.get()).build(null));
    public static final DeferredBlock<ParkedPanelBlock> PARKED_PANEL = BLOCKS.registerBlock(
        "parked_panel", ParkedPanelBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredBlock<CockpitDoorBlock> COCKPIT_DOOR = BLOCKS.registerBlock(
        "cockpit_door", CockpitDoorBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CockpitDoorBlockEntity>> COCKPIT_DOOR_ENTITY =
        BLOCK_ENTITIES.register("cockpit_door", () -> BlockEntityType.Builder.of(CockpitDoorBlockEntity::new, COCKPIT_DOOR.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> PLUG_DOOR_HISS = sound("plug_door_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> PLUG_DOOR_LATCH = sound("plug_door_latch");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_ALARM = sound("door_alarm");
    public static final DeferredBlock<AirstairControllerBlock> AIRSTAIR_CONTROLLER = BLOCKS.registerBlock(
        "airstair_controller", AirstairControllerBlock::new, metal(MapColor.COLOR_YELLOW)
    );
    public static final DeferredBlock<AirstairCallButtonBlock> AIRSTAIR_CALL_BUTTON = BLOCKS.registerBlock(
        "airstair_call_button",
        properties -> new AirstairCallButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<AirstairButtonBlock> AIRSTAIR_BUTTON = BLOCKS.registerBlock(
        "airstair_button",
        properties -> new AirstairButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<DoorButtonBlock> DOOR_BUTTON = BLOCKS.registerBlock(
        "door_button",
        properties -> new DoorButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirstairBlockEntity>> AIRSTAIR_CONTROLLER_ENTITY =
        BLOCK_ENTITIES.register("airstair_controller", () -> BlockEntityType.Builder.of(AirstairBlockEntity::new, AIRSTAIR_CONTROLLER.get()).build(null));
    public static final DeferredBlock<AirstairStepBlock> AIRSTAIR_STEP = BLOCKS.registerBlock(
        "airstair_step", SableFlight::airstairStep,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> AIRSTAIR_MOTOR = sound("airstair_motor");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIRSTAIR_LATCH = sound("airstair_latch");

    public static final DeferredBlock<SlideControlBlock> SLIDE_CONTROL = BLOCKS.registerBlock(
        "slide_control", SlideControlBlock::new, metal(MapColor.COLOR_RED)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlideControlBlockEntity>> SLIDE_CONTROL_ENTITY =
        BLOCK_ENTITIES.register("slide_control", () -> BlockEntityType.Builder.of(SlideControlBlockEntity::new, SLIDE_CONTROL.get()).build(null));
    public static final DeferredItem<BlockItem> SLIDE_CONTROL_ITEM = ITEMS.registerSimpleBlockItem(SLIDE_CONTROL);
    public static final DeferredBlock<SlideStepBlock> SLIDE_STEP = BLOCKS.registerBlock(
        "slide_step", SableFlight::slideStep,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<SlideRide>> SLIDE_RIDE = ENTITY_TYPES.register(
        "slide_ride", () -> EntityType.Builder.<SlideRide>of(SlideRide::new, MobCategory.MISC).sized(0.5F, 0.25F)
            .clientTrackingRange(10).updateInterval(20).noSummon().fireImmune().build("slide_ride")
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_INFLATE = sound("slide_inflate");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_DEFLATE = sound("slide_deflate");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLIDE_WHOOSH = sound("slide_whoosh");

    public static final DeferredBlock<ShellBlock> AIRFRAME_SHELL = BLOCKS.registerBlock(
        "airframe_shell", properties -> new ShellBlock(properties, SkylinersRegistry.AIRFRAME_PANEL), metal(MapColor.SNOW)
    );
    public static final DeferredBlock<SpaceRockBlock> SPACE_ROCK = BLOCKS.registerBlock("space_rock", SpaceRockBlock::new, spaceRock(0));
    public static final DeferredBlock<SpaceRockBlock> SPACE_ROCK_MAGMA = BLOCKS.registerBlock("space_rock_magma", SpaceRockBlock::new, spaceRock(MAGMA_ROCK_LIGHT));
    public static final DeferredBlock<CabinWindowShellBlock> CABIN_WINDOW_SHELL = BLOCKS.registerBlock(
        "cabin_window_shell", properties -> new CabinWindowShellBlock(properties, SkylinersRegistry.CABIN_WINDOW), glass()
    );
    public static final DeferredBlock<OvalWindowBlock> OVAL_WINDOW = BLOCKS.registerBlock("oval_window", OvalWindowBlock::new, glass());
    public static final DeferredBlock<FlatOvalWindowBlock> FLAT_OVAL_WINDOW = BLOCKS.registerBlock("flat_oval_window", FlatOvalWindowBlock::new, glass());
    public static final DeferredBlock<SmallOvalWindowBlock> SMALL_OVAL_WINDOW =
        BLOCKS.registerBlock("small_oval_window", SmallOvalWindowBlock::new, glass());
    public static final DeferredBlock<FlatSmallOvalWindowBlock> FLAT_SMALL_OVAL_WINDOW =
        BLOCKS.registerBlock("flat_small_oval_window", FlatSmallOvalWindowBlock::new, glass());
    public static final DeferredBlock<PortholeBlock> PORTHOLE = BLOCKS.registerBlock("porthole", PortholeBlock::new, glass());
    public static final DeferredBlock<FlatPortholeBlock> FLAT_PORTHOLE = BLOCKS.registerBlock("flat_porthole", FlatPortholeBlock::new, glass());
    public static final DeferredBlock<LiftMachineBlock> LIFT_MACHINE = BLOCKS.registerBlock("lift_machine", LiftMachineBlock::new, metal(MapColor.METAL));
    public static final DeferredBlock<LiftFloorBlock> LIFT_FLOOR = BLOCKS.registerBlock(
        "lift_floor", LiftFloorBlock::new, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().dynamicShape()
            .isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
            .pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftMachineBlockEntity>> LIFT_MACHINE_ENTITY =
        BLOCK_ENTITIES.register("lift_machine", () -> BlockEntityType.Builder.of(LiftMachineBlockEntity::new, LIFT_MACHINE.get()).build(null));
    public static final DeferredBlock<LiftDoorBlock> LIFT_DOOR = BLOCKS.registerBlock("lift_door", LiftDoorBlock::new, glass());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftDoorBlockEntity>> LIFT_DOOR_ENTITY =
        BLOCK_ENTITIES.register("lift_door", () -> BlockEntityType.Builder.of(LiftDoorBlockEntity::new, LIFT_DOOR.get()).build(null));
    public static final DeferredBlock<LiftBoardBlock> LIFT_BOARD = BLOCKS.registerBlock("lift_board", LiftBoardBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftBoardBlockEntity>> LIFT_BOARD_ENTITY =
        BLOCK_ENTITIES.register("lift_board", () -> BlockEntityType.Builder.of(LiftBoardBlockEntity::new, LIFT_BOARD.get()).build(null));
    public static final DeferredBlock<LiftCallButtonBlock> LIFT_CALL_BUTTON = BLOCKS.registerBlock(
        "lift_call_button",
        properties -> new LiftCallButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftCallButtonBlockEntity>> LIFT_CALL_BUTTON_ENTITY =
        BLOCK_ENTITIES.register("lift_call_button", () -> BlockEntityType.Builder.of(LiftCallButtonBlockEntity::new, LIFT_CALL_BUTTON.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<LiftCar>> LIFT_CAR = ENTITY_TYPES.register(
        "lift_car", () -> EntityType.Builder.<LiftCar>of(LiftCar::new, MobCategory.MISC).sized(2.9F, 0.2F)
            .clientTrackingRange(10).updateInterval(20).noSummon().fireImmune().build("lift_car")
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_DOOR_SOUND = sound("lift_door");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_START = sound("lift_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_HUM = sound("lift_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_CHIME_UP = sound("lift_chime_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_CHIME_DOWN = sound("lift_chime_down");
    public static final DeferredHolder<SoundEvent, SoundEvent> LIFT_MUSIC = sound("lift_music");

    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ROAR = sound("rocket_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ROAR_ABOARD = sound("rocket_roar_aboard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_ROAR_NEAR = sound("rocket_roar_near");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_SHOCKWAVE = sound("rocket_shockwave");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_IGNITION = sound("rocket_ignition");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_IGNITION_ABOARD = sound("rocket_ignition_aboard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_CUTOFF = sound("rocket_cutoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_CUTOFF_ABOARD = sound("rocket_cutoff_aboard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_JET_PUFF = sound("rocket_jet_puff");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_TOUCHDOWN = sound("rocket_touchdown");
    public static final List<DeferredHolder<SoundEvent, SoundEvent>> LAUNCH_COUNT = IntStream.rangeClosed(1, 10).mapToObj(n -> sound("launch_" + n)).toList();
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_LIFTOFF = sound("launch_liftoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_TOWER_CLEARED = sound("launch_tower_cleared");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_MAX_Q = sound("launch_max_q");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_MAIN_ENGINE_CUTOFF = sound("launch_main_engine_cutoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_LANDING_BURN = sound("launch_landing_burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> LAUNCH_BOOST = sound("launch_boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALLOUT_TOUCHDOWN = sound("callout_touchdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_BOOST = sound("rocket_boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_BOOST_ABOARD = sound("rocket_boost_aboard");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_BOOST_READY = sound("rocket_boost_ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_SCRUB = sound("rocket_scrub");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROCKET_STABILITY_ALARM = sound("rocket_stability_alarm");

    public static final DeferredHolder<SoundEvent, SoundEvent> CLUB_BAND = sound("club_band");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAMP_STEAM = sound("ramp_steam");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAMP_HYDRAULICS = sound("ramp_hydraulics");
    public static final DeferredHolder<SoundEvent, SoundEvent> RAMP_THUD = sound("ramp_thud");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_LEGS_UP = sound("freighter_legs_up");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_LEGS_DOWN = sound("freighter_legs_down");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_ENGINE_IDLE = sound("freighter_engine_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_ENGINE_ROAR = sound("freighter_engine_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_LIFT_JETS = sound("freighter_lift_jets");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_IGNITION = sound("freighter_ignition");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_SPOOL = sound("freighter_spool");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_FLYBY = sound("freighter_flyby");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_TURRET_SHOT = sound("ball_turret_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_TURRET_SERVO = sound("ball_turret_servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_TURRET_HISS = sound("ball_turret_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_TURRET_LOCK = sound("ball_turret_lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_ROCKET_LAUNCH = sound("cannon_rocket_launch");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_ROCKET_FLIGHT = sound("cannon_rocket_flight");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_ROCKET_BLAST = sound("cannon_rocket_blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANNON_ROCKET_LOAD = sound("cannon_rocket_load");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_CROSSBOW_SHOT = sound("laser_crossbow_shot");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_CROSSBOW_HIT = sound("laser_crossbow_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMP_DRIVE_SPOOL = sound("jump_drive_spool");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMP_DRIVE_SPUTTER = sound("jump_drive_sputter");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMP_DRIVE_THUMP = sound("jump_drive_thump");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMP_DRIVE_JUMP = sound("jump_drive_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_CHARGE = sound("freighter_hyperspace_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_OUT = sound("freighter_hyperspace_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_OUT_FAR = sound("freighter_hyperspace_out_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_RUSH = sound("freighter_hyperspace_rush");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_IN = sound("freighter_hyperspace_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_HYPERSPACE_IN_FAR = sound("freighter_hyperspace_in_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPOOKIE_GREET = sound("spookie_greet");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPOOKIE_HAPPY = sound("spookie_happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPOOKIE_ALARM = sound("spookie_alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPOOKIE_ROAR = sound("spookie_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_CHIRP = sound("robot_chirp");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_TRILL = sound("robot_trill");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_ALARM = sound("robot_alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROBOT_HAPPY = sound("robot_happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> RADAR_DISH_WHIRR = sound("radar_dish_whirr");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIDDEN_HATCH_OPEN = sound("hidden_hatch_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> HIDDEN_HATCH_CLOSE = sound("hidden_hatch_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_ON = sound("tractor_beam_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_OFF = sound("tractor_beam_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_HUM = sound("tractor_beam_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_LIFT = sound("tractor_beam_lift");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_ARRIVE = sound("tractor_beam_arrive");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_DROP = sound("tractor_beam_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACTOR_BEAM_REFUSED = sound("tractor_beam_refused");
    public static final DeferredHolder<SoundEvent, SoundEvent> STICKER_MAP_NEW = sound("sticker_map_new");
    public static final DeferredHolder<SoundEvent, SoundEvent> STICKER_MAP_ROW = sound("sticker_map_row");
    public static final DeferredHolder<SoundEvent, SoundEvent> STICKER_MAP_FULL = sound("sticker_map_full");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVITY_SWITCH_OFF = sound("gravity_switch_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRAVITY_SWITCH_ON = sound("gravity_switch_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZERO_GRAVITY_HUM = sound("zero_gravity_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZERO_GRAVITY_BUMP = sound("zero_gravity_bump");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_ZERO_GRAVITY = sound("freighter_computer_zero_gravity");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_BIRTHDAY = sound("freighter_computer_birthday");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAULT_CRACKLE = sound("fault_crackle");
    public static final DeferredHolder<SoundEvent, SoundEvent> FAULT_HISS = sound("fault_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_REPAIR_FIXED = sound("freighter_computer_repair_fixed");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_REPAIR_HOLDS = sound("freighter_computer_repair_holds");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_REPAIR_PATCHED = sound("freighter_computer_repair_patched");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_REPAIR_FIVE = sound("freighter_computer_repair_five");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_REPAIR_GRUMBLE = sound("freighter_computer_repair_grumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_CHARGED =
        sound("freighter_computer_jump_charged");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_FAULT =
        sound("freighter_computer_jump_fault");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_RAMP_LOWERING =
        sound("freighter_computer_ramp_lowering");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_TURRET_READY =
        sound("freighter_computer_turret_ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_COUNTDOWN =
        sound("freighter_computer_jump_countdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_MAGPIE_READY =
        sound("freighter_computer_magpie_ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_SPOOLING =
        sound("freighter_computer_jump_spooling");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_GO = sound("freighter_computer_jump_go");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_ARRIVED =
        sound("freighter_computer_jump_arrived");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_NO_PIN =
        sound("freighter_computer_jump_no_pin");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_GROUNDED =
        sound("freighter_computer_jump_grounded");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_JUMP_TOO_NEAR =
        sound("freighter_computer_jump_too_near");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_CLIMB_BOOST =
        sound("freighter_computer_climb_boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_SLAM =
        sound("freighter_computer_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_BALKED =
        sound("freighter_computer_balked");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_HOLDING =
        sound("freighter_computer_holding");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_BLACKOUT =
        sound("freighter_computer_blackout");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_SYSTEMS_BACK =
        sound("freighter_computer_systems_back");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_SLAM = sound("freighter_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_METEORS = sound("freighter_computer_meteors");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_ASTEROIDS = sound("freighter_computer_asteroids");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_FLARE = sound("freighter_computer_flare");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_ALL_CLEAR = sound("freighter_computer_all_clear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_WEATHER_ALARM = sound("space_weather_alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_METEOR_STRIKE = sound("space_meteor_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_ASTEROID_STRIKE = sound("space_asteroid_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_STICKER =
        sound("freighter_computer_sticker");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_STICKER_ROW =
        sound("freighter_computer_sticker_row");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_STICKER_BOARD =
        sound("freighter_computer_sticker_board");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_TAKEOFF =
        sound("freighter_computer_takeoff");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_LANDING =
        sound("freighter_computer_landing");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_ARRIVAL =
        sound("freighter_computer_arrival");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_SPACE =
        sound("freighter_computer_space");
    public static final DeferredHolder<SoundEvent, SoundEvent> FREIGHTER_COMPUTER_GRAVITY =
        sound("freighter_computer_gravity");
    public static final DeferredBlock<CockpitGlassBlock> COCKPIT_GLASS = BLOCKS.registerBlock(
        "cockpit_glass", properties -> new CockpitGlassBlock(properties, SkylinersRegistry.COCKPIT_WINDOW), glass()
    );
    public static final DeferredBlock<CockpitGlassBlock> HULL_GLASS = BLOCKS.registerBlock(
        "hull_glass", properties -> new CockpitGlassBlock(properties, () -> Blocks.GLASS), glass()
    );
    public static final DeferredBlock<CockpitGlassBlock> SMOKED_GLASS = BLOCKS.registerBlock(
        "smoked_glass", properties -> new CockpitGlassBlock(properties, () -> Blocks.GLASS), glass()
    );
    public static final DeferredBlock<DimmingGlassBlock> DIMMING_GLASS = BLOCKS.registerBlock(
        "dimming_glass", properties -> new DimmingGlassBlock(properties, () -> Blocks.GLASS), glass()
    );
    public static final DeferredBlock<ShellBlock> CANOPY_FRAME = BLOCKS.registerBlock(
        "canopy_frame", properties -> new ShellBlock(properties, SkylinersRegistry.ZEPPELIN_FABRIC), fabric().noOcclusion()
    );
    public static final DeferredBlock<CanopyLiningBlock> CANOPY_LINING = BLOCKS.registerBlock(
        "canopy_lining", CanopyLiningBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.NONE).noCollission().noOcclusion().noLootTable().strength(ONLY_EVER_PLACED, 3600000.0F)
            .isValidSpawn(SkylinersRegistry::never).lightLevel(state -> DOME_LIGHT_GLOW)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CanopyLiningBlockEntity>> CANOPY_LINING_ENTITY =
        BLOCK_ENTITIES.register("canopy_lining", () -> BlockEntityType.Builder.of(CanopyLiningBlockEntity::new, CANOPY_LINING.get()).build(null));

    public static final DeferredBlock<LinedShellBlock> AIRFRAME_LINED_SHELL = BLOCKS.registerBlock(
        "airframe_lined_shell", properties -> new LinedShellBlock(properties, SkylinersRegistry.AIRFRAME_PANEL), metal(MapColor.SNOW)
    );
    public static final DeferredBlock<ThrustLeverBlock> THRUST_LEVER = BLOCKS.registerBlock(
        "thrust_lever", ThrustLeverBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThrustLeverBlockEntity>> THRUST_LEVER_ENTITY =
        BLOCK_ENTITIES.register("thrust_lever", () -> BlockEntityType.Builder.of(ThrustLeverBlockEntity::new, THRUST_LEVER.get()).build(null));
    public static final DeferredBlock<TillerBlock> TILLER = BLOCKS.registerBlock("tiller", TillerBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion());
    public static final DeferredBlock<JumpSwitchBlock> JUMP_SWITCH = BLOCKS.registerBlock(
        "jump_switch", JumpSwitchBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 7)
    );
    public static final DeferredBlock<ParkingBrakeBlock> PARKING_BRAKE = BLOCKS.registerBlock(
        "parking_brake", ParkingBrakeBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredBlock<GearLeverBlock> GEAR_LEVER = BLOCKS.registerBlock(
        "gear_lever", GearLeverBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> state.getValue(GearLeverBlock.LAMPS) == GearLeverBlock.Lamps.OFF ? 0 : 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GearLeverBlockEntity>> GEAR_LEVER_ENTITY =
        BLOCK_ENTITIES.register("gear_lever", () -> BlockEntityType.Builder.of(GearLeverBlockEntity::new, GEAR_LEVER.get()).build(null));
    public static final DeferredBlock<LaserSwitchBlock> LASER_SWITCH = BLOCKS.registerBlock(
        "laser_switch", LaserSwitchBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> state.getValue(LaserSwitchBlock.ARMED) ? 7 : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaserSwitchBlockEntity>> LASER_SWITCH_ENTITY =
        BLOCK_ENTITIES.register("laser_switch", () -> BlockEntityType.Builder.of(LaserSwitchBlockEntity::new, LASER_SWITCH.get()).build(null));
    public static final DeferredBlock<LaserTurretBlock> LASER_TURRET = BLOCKS.registerBlock("laser_turret", LaserTurretBlock::new, metal(MapColor.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaserTurretBlockEntity>> LASER_TURRET_ENTITY =
        BLOCK_ENTITIES.register("laser_turret", () -> BlockEntityType.Builder.of(LaserTurretBlockEntity::new, LASER_TURRET.get()).build(null));
    public static final DeferredBlock<SelfDestructButtonBlock> SELF_DESTRUCT_BUTTON = BLOCKS.registerBlock(
        "self_destruct_button", SelfDestructButtonBlock::new,
        metal(MapColor.COLOR_RED).noOcclusion().lightLevel(state -> state.getValue(SelfDestructButtonBlock.ARMED) ? ARMED_GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SelfDestructButtonBlockEntity>> SELF_DESTRUCT_BUTTON_ENTITY =
        BLOCK_ENTITIES.register("self_destruct_button", () -> BlockEntityType.Builder.of(SelfDestructButtonBlockEntity::new, SELF_DESTRUCT_BUTTON.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LinkedControlBlockEntity>> LINKED_CONTROL_ENTITY =
        BLOCK_ENTITIES.register("linked_control", () -> BlockEntityType.Builder.of(LinkedControlBlockEntity::new, TILLER.get(), PARKING_BRAKE.get(), JUMP_SWITCH.get()).build(null));
    public static final DeferredBlock<AutopilotBlock> AUTOPILOT = BLOCKS.registerBlock(
        "autopilot", AutopilotBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 7)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutopilotBlockEntity>> AUTOPILOT_ENTITY =
        BLOCK_ENTITIES.register("autopilot", () -> BlockEntityType.Builder.of(AutopilotBlockEntity::new, AUTOPILOT.get()).build(null));
    public static final DeferredBlock<SurfacePanelBlock> SURFACE_PANEL = BLOCKS.registerBlock(
        "surface_panel", SurfacePanelBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredBlock<FlankScreenBlock> FLANK_SCREEN = BLOCKS.registerBlock(
        "flank_screen", FlankScreenBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .dynamicShape().sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredBlock<PilotSeatBlock> PILOT_SEAT = BLOCKS.registerBlock(
        "pilot_seat", PilotSeatBlock::new, metal(MapColor.COLOR_BLACK).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<CrewLockerBlock> CREW_LOCKER = BLOCKS.registerBlock(
        "crew_locker", CrewLockerBlock::new, metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrewLockerBlockEntity>> CREW_LOCKER_ENTITY =
        BLOCK_ENTITIES.register("crew_locker", () -> BlockEntityType.Builder.of(CrewLockerBlockEntity::new, CREW_LOCKER.get()).build(null));
    public static final DeferredItem<BlockItem> CREW_LOCKER_ITEM = ITEMS.registerSimpleBlockItem(CREW_LOCKER);
    public static final DeferredHolder<SoundEvent, SoundEvent> CREW_LOCKER_OPEN = sound("crew_locker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> CREW_LOCKER_CLOSE = sound("crew_locker_close");
    public static final DeferredBlock<NavLightBlock> NAV_LIGHT = BLOCKS.registerBlock(
        "nav_light", NavLightBlock::new, glass().lightLevel(state -> 9)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NavLightBlockEntity>> NAV_LIGHT_ENTITY =
        BLOCK_ENTITIES.register("nav_light", () -> BlockEntityType.Builder.of(NavLightBlockEntity::new, NAV_LIGHT.get()).build(null));
    public static final DeferredBlock<ThrustRelayBlock> THRUST_RELAY = BLOCKS.registerBlock("thrust_relay", ThrustRelayBlock::new, metal(MapColor.SNOW));
    public static final DeferredBlock<HullRelayBlock> HULL_RELAY = BLOCKS.registerBlock("hull_relay", HullRelayBlock::new, metal(MapColor.SNOW));
    public static final DeferredBlock<FlightDisplayBlock> FLIGHT_DISPLAY = BLOCKS.registerBlock(
        "flight_display", FlightDisplayBlock::new, metal(MapColor.COLOR_BLACK).lightLevel(state -> 7)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlightDisplayBlockEntity>> FLIGHT_DISPLAY_ENTITY =
        BLOCK_ENTITIES.register("flight_display", () -> BlockEntityType.Builder.of(FlightDisplayBlockEntity::new, FLIGHT_DISPLAY.get()).build(null));
    public static final DeferredBlock<AutopilotScreenBlock> AUTOPILOT_SCREEN = BLOCKS.registerBlock(
        "autopilot_screen", AutopilotScreenBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 9)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AutopilotScreenBlockEntity>> AUTOPILOT_SCREEN_ENTITY =
        BLOCK_ENTITIES.register("autopilot_screen", () -> BlockEntityType.Builder.of(AutopilotScreenBlockEntity::new, AUTOPILOT_SCREEN.get()).build(null));
    public static final DeferredBlock<CockpitDisplayBlock> COCKPIT_DISPLAY = BLOCKS.registerBlock(
        "cockpit_display", CockpitDisplayBlock::new,
        metal(MapColor.COLOR_BLACK).noOcclusion().noLootTable().lightLevel(state -> state.getValue(CockpitDisplayBlock.HOLDER) ? 7 : 0)
            .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CockpitDisplayBlockEntity>> COCKPIT_DISPLAY_ENTITY =
        BLOCK_ENTITIES.register("cockpit_display", () -> BlockEntityType.Builder.of(CockpitDisplayBlockEntity::new, COCKPIT_DISPLAY.get()).build(null));
    public static final DeferredBlock<TailCameraDisplayBlock> TAIL_CAMERA_DISPLAY = BLOCKS.registerBlock(
        "tail_camera_display", TailCameraDisplayBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TailCameraDisplayBlockEntity>> TAIL_CAMERA_DISPLAY_ENTITY =
        BLOCK_ENTITIES.register("tail_camera_display", () -> BlockEntityType.Builder.of(TailCameraDisplayBlockEntity::new, TAIL_CAMERA_DISPLAY.get()).build(null));
    public static final DeferredBlock<AnnouncementPanelBlock> ANNOUNCEMENT_PANEL = BLOCKS.registerBlock(
        "announcement_panel", AnnouncementPanelBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 7)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnnouncementPanelBlockEntity>> ANNOUNCEMENT_PANEL_ENTITY =
        BLOCK_ENTITIES.register("announcement_panel", () -> BlockEntityType.Builder.of(AnnouncementPanelBlockEntity::new, ANNOUNCEMENT_PANEL.get()).build(null));
    public static final DeferredBlock<FlightMapBlock> FLIGHT_MAP = BLOCKS.registerBlock(
        "flight_map", FlightMapBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 7)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlightMapBlockEntity>> FLIGHT_MAP_ENTITY =
        BLOCK_ENTITIES.register("flight_map", () -> BlockEntityType.Builder.of(FlightMapBlockEntity::new, FLIGHT_MAP.get()).build(null));
    public static final DeferredBlock<EngineCoreBlock> ENGINE_CORE = BLOCKS.registerBlock("engine_core", EngineCoreBlock::new, metal(MapColor.SNOW));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineCoreBlockEntity>> ENGINE_CORE_ENTITY =
        BLOCK_ENTITIES.register("engine_core", () -> BlockEntityType.Builder.of(EngineCoreBlockEntity::new, ENGINE_CORE.get()).build(null));
    public static final DeferredBlock<InstrumentPanelBlock> INSTRUMENT_PANEL = BLOCKS.registerBlock(
        "instrument_panel", InstrumentPanelBlock::new, metal(MapColor.COLOR_BLACK).lightLevel(state -> 7)
    );

    public static final DeferredItem<BlockItem> AIRFRAME_PANEL_ITEM = ITEMS.registerSimpleBlockItem(AIRFRAME_PANEL);
    public static final DeferredItem<BlockItem> AIRFRAME_FAIRING_ITEM = ITEMS.registerSimpleBlockItem(AIRFRAME_FAIRING);
    public static final DeferredItem<BlockItem> LIVERY_PANEL_ITEM = ITEMS.registerSimpleBlockItem(LIVERY_PANEL);
    public static final DeferredItem<BlockItem> CABIN_WINDOW_ITEM = ITEMS.registerSimpleBlockItem(CABIN_WINDOW);
    public static final DeferredItem<BlockItem> COCKPIT_WINDOW_ITEM = ITEMS.registerSimpleBlockItem(COCKPIT_WINDOW);
    public static final DeferredItem<BlockItem> CABIN_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(CABIN_FLOOR);
    public static final DeferredItem<DoubleHighBlockItem> AIRLINER_DOOR_ITEM = ITEMS.register(
        "airliner_door", () -> new DoubleHighBlockItem(AIRLINER_DOOR.get(), new Item.Properties())
    );
    public static final DeferredItem<BlockItem> ENGINE_INTAKE_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_INTAKE);
    public static final DeferredItem<BlockItem> CABIN_LIGHT_ITEM = ITEMS.registerSimpleBlockItem(CABIN_LIGHT);
    public static final DeferredItem<BlockItem> LANDING_GEAR_ITEM = ITEMS.registerSimpleBlockItem(LANDING_GEAR);
    public static final DeferredItem<BlockItem> LANDING_GEAR_TIRE_ITEM = ITEMS.registerSimpleBlockItem(LANDING_GEAR_TIRE);
    public static final DeferredItem<BlockItem> GEAR_BAY_ITEM = ITEMS.registerSimpleBlockItem(GEAR_BAY);
    public static final DeferredItem<BlockItem> THRUST_LEVER_ITEM = ITEMS.registerSimpleBlockItem(THRUST_LEVER);
    public static final DeferredItem<BlockItem> INSTRUMENT_PANEL_ITEM = ITEMS.registerSimpleBlockItem(INSTRUMENT_PANEL);
    public static final DeferredItem<BlockItem> AUTOPILOT_ITEM = ITEMS.registerSimpleBlockItem(AUTOPILOT);
    public static final DeferredItem<BlockItem> FLIGHT_DISPLAY_ITEM = ITEMS.registerSimpleBlockItem(FLIGHT_DISPLAY);
    public static final DeferredItem<BlockItem> TAIL_CAMERA_DISPLAY_ITEM = ITEMS.registerSimpleBlockItem(TAIL_CAMERA_DISPLAY);
    public static final DeferredItem<BlockItem> ANNOUNCEMENT_PANEL_ITEM = ITEMS.registerSimpleBlockItem(ANNOUNCEMENT_PANEL);
    public static final DeferredItem<BlockItem> FLIGHT_MAP_ITEM = ITEMS.registerSimpleBlockItem(FLIGHT_MAP);
    public static final DeferredItem<BlockItem> TILLER_ITEM = ITEMS.registerSimpleBlockItem(TILLER);
    public static final DeferredItem<BlockItem> PARKING_BRAKE_ITEM = ITEMS.registerSimpleBlockItem(PARKING_BRAKE);
    public static final DeferredItem<BlockItem> GEAR_LEVER_ITEM = ITEMS.registerSimpleBlockItem(GEAR_LEVER);
    public static final DeferredItem<BlockItem> LASER_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(LASER_SWITCH);
    public static final DeferredItem<BlockItem> LASER_TURRET_ITEM = ITEMS.registerSimpleBlockItem(LASER_TURRET);
    public static final DeferredItem<BlockItem> SELF_DESTRUCT_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(SELF_DESTRUCT_BUTTON);
    public static final DeferredItem<BlockItem> PILOT_SEAT_ITEM = ITEMS.registerSimpleBlockItem(PILOT_SEAT);
    public static final DeferredItem<BlockItem> NAV_LIGHT_ITEM = ITEMS.registerSimpleBlockItem(NAV_LIGHT);
    public static final DeferredItem<BlockItem> AIRSTAIR_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(AIRSTAIR_CONTROLLER);
    public static final DeferredItem<BlockItem> AIRSTAIR_CALL_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(AIRSTAIR_CALL_BUTTON);
    public static final DeferredItem<BlockItem> AIRSTAIR_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(AIRSTAIR_BUTTON);
    public static final DeferredItem<BlockItem> DOOR_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(DOOR_BUTTON);

    public static final DeferredBlock<JumpLightBlock> JUMP_LIGHT = BLOCKS.registerBlock(
        "jump_light", JumpLightBlock::new, glass().lightLevel(state -> state.getValue(JumpLightBlock.SIGNAL).light())
    );
    public static final DeferredBlock<ParachuteRackBlock> PARACHUTE_RACK = BLOCKS.registerBlock(
        "parachute_rack", ParachuteRackBlock::new, metal(MapColor.COLOR_GREEN)
    );
    public static final DeferredBlock<PaperPlaneBoxBlock> PAPER_PLANE_BOX = BLOCKS.registerBlock(
        "paper_plane_box", PaperPlaneBoxBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD)
    );
    public static final DeferredBlock<LandingTargetBlock> LANDING_TARGET = BLOCKS.registerBlock(
        "landing_target", LandingTargetBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.5F).sound(SoundType.WOOL)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LandingTargetBlockEntity>> LANDING_TARGET_ENTITY =
        BLOCK_ENTITIES.register("landing_target", () -> BlockEntityType.Builder.of(LandingTargetBlockEntity::new, LANDING_TARGET.get()).build(null));
    public static final DeferredItem<ParachuteItem> PARACHUTE = ITEMS.register("parachute", () -> new ParachuteItem(new Item.Properties()));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PARACHUTE_OPEN = DATA_COMPONENTS.registerComponentType(
        "parachute_open", builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
    );
    public static final DeferredItem<BlockItem> JUMP_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(JUMP_SWITCH);
    public static final DeferredItem<BlockItem> JUMP_LIGHT_ITEM = ITEMS.registerSimpleBlockItem(JUMP_LIGHT);
    public static final DeferredItem<BlockItem> PARACHUTE_RACK_ITEM = ITEMS.registerSimpleBlockItem(PARACHUTE_RACK);
    public static final DeferredItem<BlockItem> PAPER_PLANE_BOX_ITEM = ITEMS.registerSimpleBlockItem(PAPER_PLANE_BOX);
    public static final DeferredItem<BlockItem> LANDING_TARGET_ITEM = ITEMS.registerSimpleBlockItem(LANDING_TARGET);

    public static final DeferredBlock<HandsetBlock> HANDSET = BLOCKS.registerBlock("handset", HandsetBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion());
    public static final DeferredBlock<TowerRadioBlock> TOWER_RADIO = BLOCKS.registerBlock("tower_radio", TowerRadioBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadioBlockEntity>> RADIO_ENTITY =
        BLOCK_ENTITIES.register("radio", () -> BlockEntityType.Builder.of(RadioBlockEntity::new, HANDSET.get(), TOWER_RADIO.get()).build(null));
    public static final DeferredItem<BlockItem> HANDSET_ITEM = ITEMS.registerSimpleBlockItem(HANDSET);
    public static final DeferredItem<BlockItem> TOWER_RADIO_ITEM = ITEMS.registerSimpleBlockItem(TOWER_RADIO);

    public static final DeferredBlock<TowerRadarBlock> TOWER_RADAR = BLOCKS.registerBlock(
        "tower_radar", TowerRadarBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TowerRadarBlockEntity>> TOWER_RADAR_ENTITY =
        BLOCK_ENTITIES.register("tower_radar", () -> BlockEntityType.Builder.of(TowerRadarBlockEntity::new, TOWER_RADAR.get()).build(null));
    public static final DeferredBlock<TransponderBlock> TRANSPONDER = BLOCKS.registerBlock(
        "transponder", TransponderBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TransponderBlockEntity>> TRANSPONDER_ENTITY =
        BLOCK_ENTITIES.register("transponder", () -> BlockEntityType.Builder.of(TransponderBlockEntity::new, TRANSPONDER.get()).build(null));
    public static final DeferredItem<BlockItem> TOWER_RADAR_ITEM = ITEMS.registerSimpleBlockItem(TOWER_RADAR);
    public static final DeferredItem<BlockItem> TRANSPONDER_ITEM = ITEMS.registerSimpleBlockItem(TRANSPONDER);
    public static final DeferredBlock<MotionSensorBlock> MOTION_SENSOR = BLOCKS.registerBlock(
        "motion_sensor", MotionSensorBlock::new, metal(MapColor.SNOW).lightLevel(state -> state.getValue(MotionSensorBlock.POWERED) ? 3 : 0)
    );
    public static final DeferredItem<BlockItem> MOTION_SENSOR_ITEM = ITEMS.registerSimpleBlockItem(MOTION_SENSOR);
    public static final DeferredBlock<LiftPanelBlock> LIFT_PANEL = BLOCKS.registerBlock(
        "lift_panel", LiftPanelBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.METAL).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftPanelBlockEntity>> LIFT_PANEL_ENTITY =
        BLOCK_ENTITIES.register("lift_panel", () -> BlockEntityType.Builder.of(LiftPanelBlockEntity::new, LIFT_PANEL.get()).build(null));
    public static final DeferredItem<BlockItem> LIFT_PANEL_ITEM = ITEMS.registerSimpleBlockItem(LIFT_PANEL);
    public static final DeferredBlock<WindSockBlock> WIND_SOCK = BLOCKS.registerBlock(
        "wind_sock", WindSockBlock::new, metal(MapColor.COLOR_ORANGE).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindSockBlockEntity>> WIND_SOCK_ENTITY =
        BLOCK_ENTITIES.register("wind_sock", () -> BlockEntityType.Builder.of(WindSockBlockEntity::new, WIND_SOCK.get()).build(null));
    public static final DeferredItem<BlockItem> WIND_SOCK_ITEM = ITEMS.registerSimpleBlockItem(WIND_SOCK);
    public static final DeferredBlock<AtisScreenBlock> ATIS_SCREEN = BLOCKS.registerBlock(
        "atis_screen", AtisScreenBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AtisScreenBlockEntity>> ATIS_SCREEN_ENTITY =
        BLOCK_ENTITIES.register("atis_screen", () -> BlockEntityType.Builder.of(AtisScreenBlockEntity::new, ATIS_SCREEN.get()).build(null));
    public static final DeferredItem<BlockItem> ATIS_SCREEN_ITEM = ITEMS.registerSimpleBlockItem(ATIS_SCREEN);
    public static final DeferredBlock<FlightStripBoardBlock> FLIGHT_STRIP_BOARD = BLOCKS.registerBlock(
        "flight_strip_board", FlightStripBoardBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlightStripBoardBlockEntity>> FLIGHT_STRIP_BOARD_ENTITY =
        BLOCK_ENTITIES.register("flight_strip_board", () -> BlockEntityType.Builder.of(FlightStripBoardBlockEntity::new, FLIGHT_STRIP_BOARD.get()).build(null));
    public static final DeferredItem<BlockItem> FLIGHT_STRIP_BOARD_ITEM = ITEMS.registerSimpleBlockItem(FLIGHT_STRIP_BOARD);

    public static final DeferredBlock<JetBridgeBlock> JET_BRIDGE = BLOCKS.registerBlock("jet_bridge", JetBridgeBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JetBridgeBlockEntity>> JET_BRIDGE_ENTITY =
        BLOCK_ENTITIES.register("jet_bridge", () -> BlockEntityType.Builder.of(JetBridgeBlockEntity::new, JET_BRIDGE.get()).build(null));
    public static final DeferredItem<BlockItem> JET_BRIDGE_ITEM = ITEMS.registerSimpleBlockItem(JET_BRIDGE);

    public static final DeferredBlock<CheckInDeskBlock> CHECK_IN_DESK = BLOCKS.registerBlock("check_in_desk", CheckInDeskBlock::new, metal(MapColor.COLOR_BLUE));
    public static final DeferredItem<BlockItem> CHECK_IN_DESK_ITEM = ITEMS.registerSimpleBlockItem(CHECK_IN_DESK);
    public static final DeferredItem<BoardingPassItem> BOARDING_PASS = ITEMS.register("boarding_pass", () -> new BoardingPassItem(new Item.Properties()));
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Passengers.Trip>> TRIP = ATTACHMENT_TYPES.register(
        "trip", () -> AttachmentType.builder(() -> Passengers.Trip.boarding(Vec3.ZERO, null)).serialize(Passengers.Trip.CODEC).build()
    );

    public static final DeferredBlock<SeatbeltSwitchBlock> SEATBELT_SWITCH = BLOCKS.registerBlock(
        "seatbelt_switch", SeatbeltSwitchBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 7)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeatbeltSwitchBlockEntity>> SEATBELT_SWITCH_ENTITY =
        BLOCK_ENTITIES.register("seatbelt_switch", () -> BlockEntityType.Builder.of(SeatbeltSwitchBlockEntity::new, SEATBELT_SWITCH.get()).build(null));
    public static final DeferredBlock<SeatbeltSignBlock> SEATBELT_SIGN = BLOCKS.registerBlock(
        "seatbelt_sign", SeatbeltSignBlock::new, glass().lightLevel(state -> state.getValue(SeatbeltSignBlock.LIT) ? 4 : 0)
    );
    public static final DeferredItem<BlockItem> SEATBELT_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(SEATBELT_SWITCH);
    public static final DeferredItem<BlockItem> SEATBELT_SIGN_ITEM = ITEMS.registerSimpleBlockItem(SEATBELT_SIGN);

    public static final DeferredBlock<LightStripBlock> LIGHT_STRIP = BLOCKS.registerBlock(
        "light_strip", LightStripBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
            .lightLevel(state -> Brightness.light(state, 15))
    );
    public static final DeferredBlock<PendantLightBlock> PENDANT_LIGHT = BLOCKS.registerBlock(
        "pendant_light", PendantLightBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.3F).sound(SoundType.LANTERN).noOcclusion()
            .lightLevel(state -> Brightness.light(state, 15))
    );
    public static final DeferredBlock<LightCableBlock> LIGHT_CABLE = BLOCKS.registerBlock(
        "light_cable", LightCableBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.2F).sound(SoundType.CHAIN).noOcclusion()
    );
    public static final DeferredBlock<WallLightBlock> WALL_LIGHT = BLOCKS.registerBlock(
        "wall_light", WallLightBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.3F).sound(SoundType.LANTERN).noOcclusion()
            .lightLevel(WallLightBlock::light)
    );
    public static final DeferredBlock<HaloLightBlock> HALO_LIGHT = BLOCKS.registerBlock(
        "halo_light", HaloLightBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(HaloLightBlock::light)
    );
    public static final DeferredBlock<FloorLightBlock> FLOOR_LIGHT = BLOCKS.registerBlock(
        "floor_light", FloorLightBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.3F).sound(SoundType.GLASS).noOcclusion().lightLevel(FloorLightBlock::light)
    );
    public static final DeferredBlock<OverheadBinBlock> OVERHEAD_BIN = BLOCKS.registerBlock(
        "overhead_bin", OverheadBinBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5F).sound(SoundType.WOOD).noOcclusion().isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OverheadBinBlockEntity>> OVERHEAD_BIN_ENTITY =
        BLOCK_ENTITIES.register("overhead_bin", () -> BlockEntityType.Builder.of(OverheadBinBlockEntity::new, OVERHEAD_BIN.get()).build(null));
    public static final DeferredBlock<CabinLightBlock> STARLIGHT_PANEL = BLOCKS.registerBlock(
        "starlight_panel", CabinLightBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.5F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
            .lightLevel(state -> CabinLightBlock.light(state, STARLIGHT_GLOW))
    );
    public static final DeferredBlock<SteelGirderBlock> STEEL_GIRDER = BLOCKS.registerBlock(
        "steel_girder", SteelGirderBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredBlock<TransparentBlock> LIFT_GLASS = BLOCKS.registerBlock("lift_glass", TransparentBlock::new, glass());
    public static final DeferredBlock<ShaftDecorBlock> SHAFT_DECOR = BLOCKS.registerBlock(
        "shaft_decor", ShaftDecorBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.3F).sound(SoundType.WOOL).noOcclusion()
            .lightLevel(ShaftDecorBlock::glow).pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<Block> PADDED_BULKHEAD = BLOCKS.registerSimpleBlock(
        "padded_bulkhead", BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(1.0F, 6.0F).sound(SoundType.WOOL)
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> PADDED_BULKHEAD_ITEM = ITEMS.registerSimpleBlockItem(PADDED_BULKHEAD);
    public static final DeferredBlock<EngineGrilleBlock> ENGINE_GRILLE = BLOCKS.registerBlock(
        "engine_grille", EngineGrilleBlock::new, metal(MapColor.COLOR_GRAY).lightLevel(EngineGrilleBlock::light)
    );
    public static final DeferredItem<BlockItem> ENGINE_GRILLE_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_GRILLE);
    public static final DeferredBlock<DeckRobotBlock> DECK_ROBOT = BLOCKS.registerBlock(
        "deck_robot", DeckRobotBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeckRobotBlockEntity>> DECK_ROBOT_ENTITY =
        BLOCK_ENTITIES.register("deck_robot", () -> BlockEntityType.Builder.of(DeckRobotBlockEntity::new, DECK_ROBOT.get()).build(null));
    public static final DeferredItem<BlockItem> DECK_ROBOT_ITEM = ITEMS.registerSimpleBlockItem(DECK_ROBOT);
    public static final DeferredBlock<RampDeckBlock> RAMP_DECK = BLOCKS.registerBlock(
        "ramp_deck", SableFlight::rampDeck,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredBlock<RampPlateBlock> RAMP_PLATE = BLOCKS.registerBlock(
        "ramp_plate", SableFlight::rampPlate,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredBlock<RampPanelBlock> RAMP_PANEL = BLOCKS.registerBlock(
        "ramp_panel", RampPanelBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion().noLootTable().lightLevel(RampPanelBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RampPanelBlockEntity>> RAMP_PANEL_ENTITY =
        BLOCK_ENTITIES.register("ramp_panel", () -> BlockEntityType.Builder.of(RampPanelBlockEntity::new, RAMP_PANEL.get()).build(null));
    public static final DeferredBlock<RampButtonBlock> RAMP_BUTTON = BLOCKS.registerBlock(
        "ramp_button", properties -> new RampButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> RAMP_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(RAMP_BUTTON);
    public static final DeferredBlock<LaserCannonBlock> LASER_CANNON = BLOCKS.registerBlock(
        "laser_cannon", LaserCannonBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion().dynamicShape()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaserCannonBlockEntity>> LASER_CANNON_ENTITY =
        BLOCK_ENTITIES.register("laser_cannon", () -> BlockEntityType.Builder.of(LaserCannonBlockEntity::new, LASER_CANNON.get()).build(null));
    public static final DeferredItem<BlockItem> LASER_CANNON_ITEM = ITEMS.registerSimpleBlockItem(LASER_CANNON);
    public static final DeferredHolder<EntityType<?>, EntityType<CannonRocket>> CANNON_ROCKET = ENTITY_TYPES.register(
        "cannon_rocket", () -> EntityType.Builder.<CannonRocket>of(CannonRocket::new, MobCategory.MISC).sized(0.25F, 0.25F)
            .clientTrackingRange(10).updateInterval(1).noSave().build("cannon_rocket")
    );
    public static final DeferredBlock<SatelliteDishBlock> SATELLITE_DISH = BLOCKS.registerBlock(
        "satellite_dish", properties -> new SatelliteDishBlock(properties, HullFittings.SATELLITE_DISH, HullFittings.SMALL_DISH),
        metal(MapColor.COLOR_LIGHT_GRAY).noOcclusion().dynamicShape()
    );
    public static final DeferredItem<BlockItem> SATELLITE_DISH_ITEM = ITEMS.registerSimpleBlockItem(SATELLITE_DISH);
    public static final DeferredBlock<SatelliteDishBlock> BIG_SATELLITE_DISH = BLOCKS.registerBlock(
        "big_satellite_dish", properties -> new SatelliteDishBlock(properties, HullFittings.BIG_SATELLITE_DISH, HullFittings.BIG_DISH),
        metal(MapColor.COLOR_LIGHT_GRAY).noOcclusion().dynamicShape()
    );
    public static final DeferredItem<BlockItem> BIG_SATELLITE_DISH_ITEM = ITEMS.registerSimpleBlockItem(BIG_SATELLITE_DISH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SatelliteDishBlockEntity>> SATELLITE_DISH_ENTITY = BLOCK_ENTITIES.register(
        "satellite_dish", () -> BlockEntityType.Builder.of(SatelliteDishBlockEntity::new, SATELLITE_DISH.get(), BIG_SATELLITE_DISH.get()).build(null));
    public static final DeferredBlock<HullFittingBlock> ANTENNA_MAST = BLOCKS.registerBlock(
        "antenna_mast", properties -> new HullFittingBlock(properties, HullFittings.ANTENNA_MAST), metal(MapColor.COLOR_LIGHT_GRAY).noOcclusion()
    );
    public static final DeferredItem<BlockItem> ANTENNA_MAST_ITEM = ITEMS.registerSimpleBlockItem(ANTENNA_MAST);
    public static final DeferredBlock<HullFittingBlock> SENSOR_DOME = BLOCKS.registerBlock(
        "sensor_dome", properties -> new HullFittingBlock(properties, HullFittings.SENSOR_DOME), metal(MapColor.SNOW).noOcclusion()
            .lightLevel(state -> SENSOR_GLOW)
    );
    public static final DeferredItem<BlockItem> SENSOR_DOME_ITEM = ITEMS.registerSimpleBlockItem(SENSOR_DOME);
    public static final DeferredBlock<HullFittingBlock> HEAT_SINK = BLOCKS.registerBlock(
        "heat_sink", properties -> new HullFittingBlock(properties, HullFittings.HEAT_SINK), metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredItem<BlockItem> HEAT_SINK_ITEM = ITEMS.registerSimpleBlockItem(HEAT_SINK);
    public static final DeferredBlock<ExhaustVentBlock> EXHAUST_VENT = BLOCKS.registerBlock(
        "exhaust_vent", properties -> new ExhaustVentBlock(properties, HullFittings.EXHAUST_VENT, ExhaustVentBlock.STACK_MOUTH),
        metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredItem<BlockItem> EXHAUST_VENT_ITEM = ITEMS.registerSimpleBlockItem(EXHAUST_VENT);
    public static final DeferredBlock<ExhaustVentBlock> VENT_GRILLE = BLOCKS.registerBlock(
        "vent_grille", properties -> new ExhaustVentBlock(properties, HullFittings.VENT_GRILLE, ExhaustVentBlock.GRILLE_MOUTH),
        metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredItem<BlockItem> VENT_GRILLE_ITEM = ITEMS.registerSimpleBlockItem(VENT_GRILLE);
    public static final DeferredBlock<HullFittingBlock> HULL_MACHINERY = BLOCKS.registerBlock(
        "hull_machinery", properties -> new HullFittingBlock(properties, HullFittings.HULL_MACHINERY), metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredItem<BlockItem> HULL_MACHINERY_ITEM = ITEMS.registerSimpleBlockItem(HULL_MACHINERY);
    public static final DeferredBlock<HullFittingBlock> HULL_FLOODLIGHT = BLOCKS.registerBlock(
        "hull_floodlight", properties -> new HullFittingBlock(properties, HullFittings.HULL_FLOODLIGHT), metal(MapColor.COLOR_GRAY).noOcclusion()
            .lightLevel(state -> HULL_FLOODLIGHT_GLOW)
    );
    public static final DeferredItem<BlockItem> HULL_FLOODLIGHT_ITEM = ITEMS.registerSimpleBlockItem(HULL_FLOODLIGHT);
    public static final DeferredBlock<ShellBlock> FREIGHTER_COVER = BLOCKS.registerBlock(
        "freighter_cover", properties -> new ShellBlock(properties, SkylinersRegistry.FREIGHTER_COVER_ITEM), fabric()
    );
    public static final DeferredItem<BlockItem> FREIGHTER_COVER_ITEM = ITEMS.registerSimpleBlockItem(FREIGHTER_COVER);
    public static final DeferredBlock<ShellBlock> HULL_PLATE_DARK = BLOCKS.registerBlock(
        "hull_plate_dark", properties -> new ShellBlock(properties, SkylinersRegistry.HULL_PLATE_DARK_ITEM), metal(MapColor.COLOR_GRAY)
    );
    public static final DeferredItem<BlockItem> HULL_PLATE_DARK_ITEM = ITEMS.registerSimpleBlockItem(HULL_PLATE_DARK);
    public static final DeferredBlock<ShellBlock> HULL_PLATE_RIVETED = BLOCKS.registerBlock(
        "hull_plate_riveted", properties -> new ShellBlock(properties, SkylinersRegistry.HULL_PLATE_RIVETED_ITEM), metal(MapColor.METAL)
    );
    public static final DeferredItem<BlockItem> HULL_PLATE_RIVETED_ITEM = ITEMS.registerSimpleBlockItem(HULL_PLATE_RIVETED);
    public static final DeferredBlock<ShellBlock> HULL_PLATE_PATCHED = BLOCKS.registerBlock(
        "hull_plate_patched", properties -> new ShellBlock(properties, SkylinersRegistry.HULL_PLATE_PATCHED_ITEM), metal(MapColor.COLOR_LIGHT_GRAY)
    );
    public static final DeferredItem<BlockItem> HULL_PLATE_PATCHED_ITEM = ITEMS.registerSimpleBlockItem(HULL_PLATE_PATCHED);
    public static final DeferredBlock<ShellBlock> HAZARD_PLATE = BLOCKS.registerBlock(
        "hazard_plate", properties -> new ShellBlock(properties, SkylinersRegistry.HAZARD_PLATE_ITEM), metal(MapColor.COLOR_YELLOW)
    );
    public static final DeferredItem<BlockItem> HAZARD_PLATE_ITEM = ITEMS.registerSimpleBlockItem(HAZARD_PLATE);
    public static final DeferredBlock<ShellBlock> HULL_LIGHT_BAND = BLOCKS.registerBlock(
        "hull_light_band", properties -> new ShellBlock(properties, SkylinersRegistry.HULL_LIGHT_BAND_ITEM),
        metal(MapColor.COLOR_CYAN).lightLevel(state -> LIGHT_BAND_GLOW)
    );
    public static final DeferredItem<BlockItem> HULL_LIGHT_BAND_ITEM = ITEMS.registerSimpleBlockItem(HULL_LIGHT_BAND);
    public static final DeferredBlock<HullFittingBlock> HULL_LIGHT_STRIP = BLOCKS.registerBlock(
        "hull_light_strip", properties -> new HullFittingBlock(properties, HullFittings.HULL_LIGHT_STRIP),
        metal(MapColor.COLOR_CYAN).noOcclusion().lightLevel(state -> LIGHT_STRIP_GLOW)
    );
    public static final DeferredItem<BlockItem> HULL_LIGHT_STRIP_ITEM = ITEMS.registerSimpleBlockItem(HULL_LIGHT_STRIP);
    public static final DeferredBlock<BandstandBlock> BANDSTAND = BLOCKS.registerBlock(
        "bandstand", BandstandBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion()
            .lightLevel(state -> BandstandBlock.FOOTLIGHTS)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BandstandBlockEntity>> BANDSTAND_ENTITY =
        BLOCK_ENTITIES.register("bandstand", () -> BlockEntityType.Builder.of(BandstandBlockEntity::new, BANDSTAND.get()).build(null));
    public static final DeferredItem<BlockItem> BANDSTAND_ITEM = ITEMS.registerSimpleBlockItem(BANDSTAND);
    public static final DeferredHolder<EntityType<?>, EntityType<Spookie>> SPOOKIE = ENTITY_TYPES.register(
        "spookie", () -> EntityType.Builder.<Spookie>of(Spookie::new, MobCategory.MISC).sized(0.8F, 2.6F).eyeHeight(2.2F)
            .clientTrackingRange(10).fireImmune().build("spookie")
    );
    public static final DeferredBlock<SpookieHammockBlock> SPOOKIE_HAMMOCK = BLOCKS.registerBlock(
        "spookie_hammock", SpookieHammockBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpookieHammockBlockEntity>> SPOOKIE_HAMMOCK_ENTITY =
        BLOCK_ENTITIES.register("spookie_hammock", () -> BlockEntityType.Builder.of(SpookieHammockBlockEntity::new, SPOOKIE_HAMMOCK.get()).build(null));
    public static final DeferredItem<BlockItem> SPOOKIE_HAMMOCK_ITEM = ITEMS.registerSimpleBlockItem(SPOOKIE_HAMMOCK);
    public static final DeferredBlock<Block> ENGINE_GRATING = BLOCKS.registerSimpleBlock("engine_grating",
        metal(MapColor.COLOR_GRAY).lightLevel(state -> 3));
    public static final DeferredItem<BlockItem> ENGINE_GRATING_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_GRATING);
    public static final DeferredBlock<JumpDriveBlock> JUMP_DRIVE = BLOCKS.registerBlock(
        "jump_drive", JumpDriveBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion().lightLevel(JumpDriveBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<JumpDriveBlockEntity>> JUMP_DRIVE_ENTITY =
        BLOCK_ENTITIES.register("jump_drive", () -> BlockEntityType.Builder.of(JumpDriveBlockEntity::new, JUMP_DRIVE.get()).build(null));
    public static final DeferredItem<BlockItem> JUMP_DRIVE_ITEM = ITEMS.registerSimpleBlockItem(JUMP_DRIVE);
    public static final DeferredBlock<BreakerBoardBlock> BREAKER_BOARD = BLOCKS.registerBlock(
        "breaker_board", BreakerBoardBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreakerBoardBlockEntity>> BREAKER_BOARD_ENTITY =
        BLOCK_ENTITIES.register("breaker_board", () -> BlockEntityType.Builder.of(BreakerBoardBlockEntity::new, BREAKER_BOARD.get()).build(null));
    public static final DeferredItem<BlockItem> BREAKER_BOARD_ITEM = ITEMS.registerSimpleBlockItem(BREAKER_BOARD);
    public static final DeferredBlock<CoolantValveBlock> COOLANT_VALVE = BLOCKS.registerBlock(
        "coolant_valve", CoolantValveBlock::new, metal(MapColor.COLOR_RED).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoolantValveBlockEntity>> COOLANT_VALVE_ENTITY =
        BLOCK_ENTITIES.register("coolant_valve", () -> BlockEntityType.Builder.of(CoolantValveBlockEntity::new, COOLANT_VALVE.get()).build(null));
    public static final DeferredItem<BlockItem> COOLANT_VALVE_ITEM = ITEMS.registerSimpleBlockItem(COOLANT_VALVE);
    public static final DeferredBlock<TractorBeamBlock> TRACTOR_BEAM = BLOCKS.registerBlock(
        "tractor_beam", TractorBeamBlock::new,
        metal(MapColor.COLOR_GRAY).noOcclusion().lightLevel(state -> state.getValue(TractorBeamBlock.LIT) ? TractorBeamBlock.GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TractorBeamBlockEntity>> TRACTOR_BEAM_ENTITY =
        BLOCK_ENTITIES.register("tractor_beam", () -> BlockEntityType.Builder.of(TractorBeamBlockEntity::new, TRACTOR_BEAM.get()).build(null));
    public static final DeferredItem<BlockItem> TRACTOR_BEAM_ITEM = ITEMS.registerSimpleBlockItem(TRACTOR_BEAM);
    public static final DeferredBlock<BeamPadBlock> BEAM_PAD = BLOCKS.registerBlock(
        "beam_pad", BeamPadBlock::new, metal(MapColor.COLOR_GRAY).lightLevel(state -> state.getValue(BeamPadBlock.LIT) ? BeamPadBlock.GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BeamPadBlockEntity>> BEAM_PAD_ENTITY =
        BLOCK_ENTITIES.register("beam_pad", () -> BlockEntityType.Builder.of(BeamPadBlockEntity::new, BEAM_PAD.get()).build(null));
    public static final DeferredItem<BlockItem> BEAM_PAD_ITEM = ITEMS.registerSimpleBlockItem(BEAM_PAD);
    public static final DeferredBlock<GravitySwitchBlock> GRAVITY_SWITCH = BLOCKS.registerBlock(
        "gravity_switch", GravitySwitchBlock::new, metal(MapColor.COLOR_YELLOW).noOcclusion()
            .lightLevel(state -> state.getValue(GravitySwitchBlock.WEIGHTLESS) ? GravitySwitchBlock.GLOW_WEIGHTLESS : GravitySwitchBlock.GLOW)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GravitySwitchBlockEntity>> GRAVITY_SWITCH_ENTITY =
        BLOCK_ENTITIES.register("gravity_switch", () -> BlockEntityType.Builder.of(GravitySwitchBlockEntity::new, GRAVITY_SWITCH.get()).build(null));
    public static final DeferredItem<BlockItem> GRAVITY_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(GRAVITY_SWITCH);
    public static final DeferredBlock<BowlingPinBlock> BOWLING_PIN = BLOCKS.registerBlock(
        "bowling_pin", BowlingPinBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.BAMBOO_WOOD).noOcclusion()
            .pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<BowlingLaneBlock> BOWLING_LANE = BLOCKS.registerBlock(
        "bowling_lane", BowlingLaneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredBlock<BallReturnBlock> BALL_RETURN = BLOCKS.registerBlock("ball_return", BallReturnBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion());
    public static final DeferredItem<BlockItem> BOWLING_PIN_ITEM = ITEMS.registerSimpleBlockItem(BOWLING_PIN);
    public static final DeferredItem<BlockItem> BOWLING_LANE_ITEM = ITEMS.registerSimpleBlockItem(BOWLING_LANE);
    public static final DeferredItem<BlockItem> BALL_RETURN_ITEM = ITEMS.registerSimpleBlockItem(BALL_RETURN);
    public static final DeferredHolder<EntityType<?>, EntityType<BowlingBall>> BOWLING_BALL = ENTITY_TYPES.register(
        "bowling_ball", () -> EntityType.Builder.<BowlingBall>of(BowlingBall::new, MobCategory.MISC).sized(0.45F, 0.45F)
            .clientTrackingRange(8).updateInterval(2).build("bowling_ball")
    );
    public static final DeferredItem<BowlingBallItem> BOWLING_BALL_ITEM = ITEMS.register("bowling_ball", () -> new BowlingBallItem(new Item.Properties().stacksTo(4)));
    public static final DeferredHolder<SoundEvent, SoundEvent> BOWLING_ROLL = sound("bowling_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOWLING_PIN_CLONK = sound("bowling_pin_clonk");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOWLING_STRIKE = sound("bowling_strike");
    public static final DeferredBlock<CrossbowRackBlock> CROSSBOW_RACK = BLOCKS.registerBlock(
        "crossbow_rack", CrossbowRackBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.8F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrossbowRackBlockEntity>> CROSSBOW_RACK_ENTITY =
        BLOCK_ENTITIES.register("crossbow_rack", () -> BlockEntityType.Builder.of(CrossbowRackBlockEntity::new, CROSSBOW_RACK.get()).build(null));
    public static final DeferredItem<BlockItem> CROSSBOW_RACK_ITEM = ITEMS.registerSimpleBlockItem(CROSSBOW_RACK);
    public static final DeferredBlock<StickerMapBlock> STICKER_MAP = BLOCKS.registerBlock(
        "sticker_map", StickerMapBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StickerMapBlockEntity>> STICKER_MAP_ENTITY =
        BLOCK_ENTITIES.register("sticker_map", () -> BlockEntityType.Builder.of(StickerMapBlockEntity::new, STICKER_MAP.get()).build(null));
    public static final DeferredItem<BlockItem> STICKER_MAP_ITEM = ITEMS.registerSimpleBlockItem(STICKER_MAP);
    public static final DeferredBlock<FaultPanelBlock> FAULT_PANEL = BLOCKS.registerBlock(
        "fault_panel", properties -> new FaultPanelBlock(FaultPanelBlock.Kind.PANEL, properties), metal(MapColor.METAL).noOcclusion()
            .lightLevel(state -> state.getValue(FaultPanelBlock.FAULTY) ? FaultPanelBlock.FAULT_GLOW : 0)
    );
    public static final DeferredItem<BlockItem> FAULT_PANEL_ITEM = ITEMS.registerSimpleBlockItem(FAULT_PANEL);
    public static final DeferredBlock<FaultPanelBlock> LEAKY_PIPE = BLOCKS.registerBlock(
        "leaky_pipe", properties -> new FaultPanelBlock(FaultPanelBlock.Kind.PIPE, properties), metal(MapColor.METAL).noOcclusion()
            .lightLevel(state -> state.getValue(FaultPanelBlock.FAULTY) ? FaultPanelBlock.FAULT_GLOW : 0)
    );
    public static final DeferredItem<BlockItem> LEAKY_PIPE_ITEM = ITEMS.registerSimpleBlockItem(LEAKY_PIPE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FaultPanelBlockEntity>> FAULT_PANEL_ENTITY =
        BLOCK_ENTITIES.register("fault_panel", () -> BlockEntityType.Builder.of(FaultPanelBlockEntity::new, FAULT_PANEL.get(), LEAKY_PIPE.get()).build(null));
    public static final DeferredBlock<RepairBoardBlock> REPAIR_BOARD = BLOCKS.registerBlock(
        "repair_board", RepairBoardBlock::new, metal(MapColor.COLOR_GRAY).strength(1.0F).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RepairBoardBlockEntity>> REPAIR_BOARD_ENTITY =
        BLOCK_ENTITIES.register("repair_board", () -> BlockEntityType.Builder.of(RepairBoardBlockEntity::new, REPAIR_BOARD.get()).build(null));
    public static final DeferredItem<BlockItem> REPAIR_BOARD_ITEM = ITEMS.registerSimpleBlockItem(REPAIR_BOARD);
    public static final DeferredItem<Item> SPANNER = ITEMS.register("spanner", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<ConsoleBlock> CONSOLE_READOUTS = consoleModule("console_readouts", ConsoleKind.READOUTS);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_SCANNER = consoleModule("console_scanner", ConsoleKind.SCANNER);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_ENGINES = consoleModule("console_engines", ConsoleKind.ENGINES);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_SWITCHES = consoleModule("console_switches", ConsoleKind.SWITCHES);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_BOOST = consoleModule("console_boost", ConsoleKind.BOOST);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_JUMP = consoleModule("console_jump", ConsoleKind.JUMP);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_CLIMB = consoleModule("console_climb", ConsoleKind.CLIMB);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_SLAM = consoleModule("console_slam", ConsoleKind.SLAM);
    public static final DeferredBlock<ConsoleBlock> CONSOLE_SPIN = consoleModule("console_spin", ConsoleKind.SPIN);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConsoleBlockEntity>> CONSOLE_ENTITY =
        BLOCK_ENTITIES.register("console", () -> BlockEntityType.Builder.of(ConsoleBlockEntity::new, CONSOLE_READOUTS.get(),
            CONSOLE_SCANNER.get(), CONSOLE_ENGINES.get(), CONSOLE_SWITCHES.get(), CONSOLE_BOOST.get(), CONSOLE_JUMP.get(),
            CONSOLE_CLIMB.get(), CONSOLE_SLAM.get(), CONSOLE_SPIN.get()).build(null));
    public static final DeferredItem<BlockItem> CONSOLE_READOUTS_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_READOUTS);
    public static final DeferredItem<BlockItem> CONSOLE_SCANNER_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_SCANNER);
    public static final DeferredItem<BlockItem> CONSOLE_ENGINES_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_ENGINES);
    public static final DeferredItem<BlockItem> CONSOLE_SWITCHES_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_SWITCHES);
    public static final DeferredItem<BlockItem> CONSOLE_BOOST_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_BOOST);
    public static final DeferredItem<BlockItem> CONSOLE_JUMP_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_JUMP);
    public static final DeferredItem<BlockItem> CONSOLE_CLIMB_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_CLIMB);
    public static final DeferredItem<BlockItem> CONSOLE_SLAM_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_SLAM);
    public static final DeferredItem<BlockItem> CONSOLE_SPIN_ITEM = ITEMS.registerSimpleBlockItem(CONSOLE_SPIN);
    public static final DeferredBlock<FloorWindowBlock> FLOOR_WINDOW = BLOCKS.registerBlock(
        "floor_window", FloorWindowBlock::new, metal(MapColor.COLOR_LIGHT_GRAY).sound(SoundType.GLASS).noOcclusion().explosionResistance(1200F)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FloorWindowBlockEntity>> FLOOR_WINDOW_ENTITY =
        BLOCK_ENTITIES.register("floor_window", () -> BlockEntityType.Builder.of(FloorWindowBlockEntity::new, FLOOR_WINDOW.get()).build(null));
    public static final DeferredItem<FloorWindowItem> FLOOR_WINDOW_ITEM = ITEMS.register("floor_window",
        () -> new FloorWindowItem(FLOOR_WINDOW.get(), new Item.Properties()));
    public static final DeferredBlock<FloorWindowPanelBlock> FLOOR_WINDOW_PANEL = BLOCKS.registerBlock(
        "floor_window_panel", FloorWindowPanelBlock::new, metal(MapColor.COLOR_LIGHT_GRAY).noOcclusion().lightLevel(state -> 4)
    );
    public static final DeferredItem<BlockItem> FLOOR_WINDOW_PANEL_ITEM = ITEMS.registerSimpleBlockItem(FLOOR_WINDOW_PANEL);
    public static final DeferredBlock<Block> BEACH_SAND = BLOCKS.registerSimpleBlock("beach_sand",
        BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(0.5F).sound(SoundType.SAND));
    public static final DeferredItem<BlockItem> BEACH_SAND_ITEM = ITEMS.registerSimpleBlockItem(BEACH_SAND);
    public static final DeferredBlock<TropicalPieceBlock> POTTED_PALM = BLOCKS.registerBlock("potted_palm",
        properties -> new TropicalPieceBlock(properties, TropicalPieceBlock.PALM),
        BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.5F).sound(SoundType.AZALEA_LEAVES).noOcclusion());
    public static final DeferredItem<BlockItem> POTTED_PALM_ITEM = ITEMS.registerSimpleBlockItem(POTTED_PALM);
    public static final DeferredBlock<TropicalPieceBlock> PARASOL = BLOCKS.registerBlock("parasol",
        properties -> new TropicalPieceBlock(properties, TropicalPieceBlock.PARASOL),
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.5F).sound(SoundType.WOOL).noOcclusion());
    public static final DeferredItem<BlockItem> PARASOL_ITEM = ITEMS.registerSimpleBlockItem(PARASOL);
    public static final DeferredBlock<SunLoungerBlock> SUN_LOUNGER = BLOCKS.registerBlock("sun_lounger", SunLoungerBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(0.5F).sound(SoundType.BAMBOO_WOOD).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never));
    public static final DeferredItem<BlockItem> SUN_LOUNGER_ITEM = ITEMS.registerSimpleBlockItem(SUN_LOUNGER);
    public static final DeferredBlock<TikiTorchBlock> TIKI_TORCH = BLOCKS.registerBlock("tiki_torch", TikiTorchBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.3F).sound(SoundType.BAMBOO).noOcclusion().lightLevel(state -> 14));
    public static final DeferredItem<BlockItem> TIKI_TORCH_ITEM = ITEMS.registerSimpleBlockItem(TIKI_TORCH);
    public static final DeferredItem<LaserCrossbowItem> LASER_CROSSBOW = ITEMS.register("laser_crossbow",
        () -> new LaserCrossbowItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> LASER_CROSSBOW_CHARGED = DATA_COMPONENTS.registerComponentType(
        "laser_crossbow_charged", builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserCrossbowItem.Heat>> LASER_CROSSBOW_HEAT =
        DATA_COMPONENTS.registerComponentType("laser_crossbow_heat",
            builder -> builder.persistent(LaserCrossbowItem.Heat.CODEC).networkSynchronized(LaserCrossbowItem.Heat.STREAM_CODEC));
    public static final DeferredItem<BlockItem> STEEL_GIRDER_ITEM = ITEMS.registerSimpleBlockItem(STEEL_GIRDER);
    public static final DeferredItem<BlockItem> LIFT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(LIFT_GLASS);
    public static final DeferredItem<OvalWindowItem> OVAL_WINDOW_ITEM = ITEMS.register("oval_window", () -> new OvalWindowItem(OVAL_WINDOW.get(), new Item.Properties()));
    public static final DeferredItem<OvalWindowItem> PORTHOLE_ITEM = ITEMS.register("porthole", () -> new OvalWindowItem(PORTHOLE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> SHAFT_DECOR_ITEM = ITEMS.registerSimpleBlockItem(SHAFT_DECOR);
    public static final DeferredBlock<GirderDecorBlock> GIRDER_DECOR = BLOCKS.registerBlock(
        "girder_decor", GirderDecorBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.3F).sound(SoundType.CHAIN).noOcclusion()
            .lightLevel(GirderDecorBlock::light).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> GIRDER_DECOR_ITEM = ITEMS.registerSimpleBlockItem(GIRDER_DECOR);
    public static final DeferredItem<BlockItem> STARLIGHT_PANEL_ITEM = ITEMS.registerSimpleBlockItem(STARLIGHT_PANEL);
    public static final DeferredItem<BlockItem> PENDANT_LIGHT_ITEM = ITEMS.registerSimpleBlockItem(PENDANT_LIGHT);
    public static final DeferredItem<BlockItem> LIGHT_CABLE_ITEM = ITEMS.registerSimpleBlockItem(LIGHT_CABLE);
    public static final DeferredItem<LightFittingItem> HALO_LIGHT_ITEM = ITEMS.register("halo_light", () -> new LightFittingItem(new Item.Properties()));
    public static final DeferredItem<BlockItem> OVERHEAD_BIN_ITEM = ITEMS.registerSimpleBlockItem(OVERHEAD_BIN);
    public static final DeferredBlock<PassengerScreenBlock> PASSENGER_SCREEN = BLOCKS.registerBlock(
        "passenger_screen", PassengerScreenBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.METAL).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PassengerScreenBlockEntity>> PASSENGER_SCREEN_ENTITY =
        BLOCK_ENTITIES.register("passenger_screen", () -> BlockEntityType.Builder.of(PassengerScreenBlockEntity::new, PASSENGER_SCREEN.get()).build(null));
    public static final DeferredItem<BlockItem> PASSENGER_SCREEN_ITEM = ITEMS.registerSimpleBlockItem(PASSENGER_SCREEN);
    public static final DeferredBlock<CabinLightsBlock> CABIN_LIGHTS = BLOCKS.registerBlock(
        "cabin_lights", CabinLightsBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredBlock<WindowShadesBlock> WINDOW_SHADES = BLOCKS.registerBlock(
        "window_shades", WindowShadesBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CabinControlBlockEntity>> CABIN_CONTROL_ENTITY =
        BLOCK_ENTITIES.register("cabin_control", () -> BlockEntityType.Builder.of(CabinControlBlockEntity::new, CABIN_LIGHTS.get(), WINDOW_SHADES.get()).build(null));
    public static final DeferredItem<BlockItem> CABIN_LIGHTS_ITEM = ITEMS.registerSimpleBlockItem(CABIN_LIGHTS);
    public static final DeferredItem<BlockItem> WINDOW_SHADES_ITEM = ITEMS.registerSimpleBlockItem(WINDOW_SHADES);

    public static final DeferredBlock<CurtainBlock> CABIN_CURTAIN = BLOCKS.registerBlock(
        "cabin_curtain", CurtainBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(SoundType.WOOL).noCollission().noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<Block> CABIN_PARTITION = BLOCKS.registerSimpleBlock(
        "cabin_partition", BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> CABIN_CURTAIN_ITEM = ITEMS.registerSimpleBlockItem(CABIN_CURTAIN);
    public static final DeferredItem<BlockItem> CABIN_PARTITION_ITEM = ITEMS.registerSimpleBlockItem(CABIN_PARTITION);
    public static final DeferredBlock<CabinArchBlock> CABIN_ARCH = BLOCKS.registerBlock(
        "cabin_arch", CabinArchBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.5F).sound(SoundType.WOOD).noOcclusion().isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> CABIN_ARCH_ITEM = ITEMS.registerSimpleBlockItem(CABIN_ARCH);
    public static final DeferredBlock<ExitSignBlock> EXIT_SIGN = BLOCKS.registerBlock(
        "exit_sign", ExitSignBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.5F).sound(SoundType.METAL).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never).lightLevel(state -> 4)
    );
    public static final DeferredItem<BlockItem> EXIT_SIGN_ITEM = ITEMS.registerSimpleBlockItem(EXIT_SIGN);
    public static final DeferredBlock<BulkheadSignBlock> BULKHEAD_SIGN = BLOCKS.registerBlock(
        "bulkhead_sign", BulkheadSignBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> BULKHEAD_SIGN_ITEM = ITEMS.registerSimpleBlockItem(BULKHEAD_SIGN);
    public static final DeferredBlock<WcSignBlock> WC_SIGN = BLOCKS.registerBlock(
        "wc_sign", WcSignBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WcSignBlockEntity>> WC_SIGN_ENTITY =
        BLOCK_ENTITIES.register("wc_sign", () -> BlockEntityType.Builder.of(WcSignBlockEntity::new, WC_SIGN.get()).build(null));
    public static final DeferredItem<BlockItem> WC_SIGN_ITEM = ITEMS.registerSimpleBlockItem(WC_SIGN);
    public static final DeferredBlock<OverheadWcSignBlock> OVERHEAD_WC_SIGN = BLOCKS.registerBlock(
        "overhead_wc_sign", OverheadWcSignBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.METAL).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OverheadWcSignBlockEntity>> OVERHEAD_WC_SIGN_ENTITY =
        BLOCK_ENTITIES.register("overhead_wc_sign", () -> BlockEntityType.Builder.of(OverheadWcSignBlockEntity::new, OVERHEAD_WC_SIGN.get()).build(null));
    public static final DeferredItem<BlockItem> OVERHEAD_WC_SIGN_ITEM = ITEMS.registerSimpleBlockItem(OVERHEAD_WC_SIGN);
    public static final DeferredBlock<CabinStairsBlock> CABIN_STAIRS = BLOCKS.registerBlock(
        "cabin_stairs", CabinStairsBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5F).sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<Block> CABIN_LANDING = BLOCKS.registerSimpleBlock(
        "cabin_landing", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.5F).sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<CabinRailBlock> CABIN_RAIL = BLOCKS.registerBlock("cabin_rail", CabinRailBlock::new, glass());
    public static final DeferredItem<BlockItem> CABIN_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(CABIN_STAIRS);
    public static final DeferredItem<BlockItem> CABIN_LANDING_ITEM = ITEMS.registerSimpleBlockItem(CABIN_LANDING);
    public static final DeferredItem<BlockItem> CABIN_RAIL_ITEM = ITEMS.registerSimpleBlockItem(CABIN_RAIL);
    public static final DeferredBlock<CabinSeatBlock> ECONOMY_SEAT = BLOCKS.registerBlock(
        "economy_seat", properties -> new CabinSeatBlock(properties, CabinSeatBlock.Cut.ECONOMY),
        metal(MapColor.COLOR_BLUE).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<CabinSeatBlock> BUSINESS_SEAT = BLOCKS.registerBlock(
        "business_seat", properties -> new CabinSeatBlock(properties, CabinSeatBlock.Cut.BUSINESS),
        metal(MapColor.SNOW).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> ECONOMY_SEAT_ITEM = ITEMS.registerSimpleBlockItem(ECONOMY_SEAT);
    public static final DeferredItem<BlockItem> BUSINESS_SEAT_ITEM = ITEMS.registerSimpleBlockItem(BUSINESS_SEAT);
    public static final DeferredBlock<CabinCarpetBlock> CABIN_CARPET = BLOCKS.registerBlock("cabin_carpet", CabinCarpetBlock::new, carpet());
    public static final DeferredBlock<AisleCarpetBlock> AISLE_CARPET = BLOCKS.registerBlock("aisle_carpet", AisleCarpetBlock::new, carpet());
    public static final DeferredItem<BlockItem> CABIN_CARPET_ITEM = ITEMS.registerSimpleBlockItem(CABIN_CARPET);
    public static final DeferredItem<BlockItem> AISLE_CARPET_ITEM = ITEMS.registerSimpleBlockItem(AISLE_CARPET);
    public static final DeferredBlock<GymFloorBlock> GYM_FLOOR = BLOCKS.registerBlock(
        "gym_floor", GymFloorBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> GYM_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(GYM_FLOOR);
    public static final DeferredBlock<VacuumToiletBlock> VACUUM_TOILET = BLOCKS.registerBlock(
        "vacuum_toilet", VacuumToiletBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredItem<BlockItem> VACUUM_TOILET_ITEM = ITEMS.registerSimpleBlockItem(VACUUM_TOILET);
    public static final DeferredBlock<LavatoryBasinBlock> LAVATORY_BASIN = BLOCKS.registerBlock(
        "lavatory_basin", LavatoryBasinBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredItem<BlockItem> LAVATORY_BASIN_ITEM = ITEMS.registerSimpleBlockItem(LAVATORY_BASIN);
    public static final DeferredHolder<SoundEvent, SoundEvent> TOILET_FLUSH = sound("toilet_flush");
    public static final DeferredHolder<EntityType<?>, EntityType<BlueIceChunk>> BLUE_ICE_CHUNK = ENTITY_TYPES.register(
        "blue_ice_chunk", () -> EntityType.Builder.<BlueIceChunk>of(BlueIceChunk::new, MobCategory.MISC).sized(0.6F, 0.5F)
            .clientTrackingRange(16).updateInterval(2).build("blue_ice_chunk")
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUE_ICE_CRACK = sound("blue_ice_crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLUE_ICE_BONK = sound("blue_ice_bonk");
    public static final DeferredBlock<LavIceBlock> LAV_ICE = BLOCKS.registerBlock(
        "lav_ice", LavIceBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.ICE).strength(0.2F).sound(SoundType.GLASS).noOcclusion().noLootTable()
            .pushReaction(PushReaction.DESTROY)
    );

    public static final DeferredBlock<SignalFlareBlock> SIGNAL_FLARE = BLOCKS.registerBlock(
        "signal_flare", SignalFlareBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).instabreak().sound(SoundType.WOOD).lightLevel(state -> 12)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SignalFlareBlockEntity>> SIGNAL_FLARE_ENTITY =
        BLOCK_ENTITIES.register("signal_flare", () -> BlockEntityType.Builder.of(SignalFlareBlockEntity::new, SIGNAL_FLARE.get()).build(null));
    public static final DeferredItem<BlockItem> SIGNAL_FLARE_ITEM = ITEMS.registerSimpleBlockItem(SIGNAL_FLARE);
    public static final DeferredBlock<CargoCrateBlock> CARGO_CRATE = BLOCKS.registerBlock(
        "cargo_crate", CargoCrateBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoCrateBlockEntity>> CARGO_CRATE_ENTITY =
        BLOCK_ENTITIES.register("cargo_crate", () -> BlockEntityType.Builder.of(CargoCrateBlockEntity::new, CARGO_CRATE.get()).build(null));
    public static final DeferredItem<BlockItem> CARGO_CRATE_ITEM = ITEMS.registerSimpleBlockItem(CARGO_CRATE, new Item.Properties().stacksTo(1));
    public static final DeferredBlock<DropBayBlock> DROP_BAY = BLOCKS.registerBlock("drop_bay", DropBayBlock::new, metal(MapColor.COLOR_YELLOW));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DropBayBlockEntity>> DROP_BAY_ENTITY =
        BLOCK_ENTITIES.register("drop_bay", () -> BlockEntityType.Builder.of(DropBayBlockEntity::new, DROP_BAY.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<DropBayMenu>> DROP_BAY_MENU =
        MENU_TYPES.register("drop_bay", () -> new MenuType<>(DropBayMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredBlock<DropReleaseBlock> DROP_RELEASE = BLOCKS.registerBlock(
        "drop_release", DropReleaseBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DropReleaseBlockEntity>> DROP_RELEASE_ENTITY =
        BLOCK_ENTITIES.register("drop_release", () -> BlockEntityType.Builder.of(DropReleaseBlockEntity::new, DROP_RELEASE.get()).build(null));
    public static final DeferredItem<BlockItem> DROP_BAY_ITEM = ITEMS.registerSimpleBlockItem(DROP_BAY);
    public static final DeferredItem<BlockItem> DROP_RELEASE_ITEM = ITEMS.registerSimpleBlockItem(DROP_RELEASE);
    public static final DeferredHolder<EntityType<?>, EntityType<FallingCrate>> FALLING_CRATE = ENTITY_TYPES.register(
        "falling_crate", () -> EntityType.Builder.<FallingCrate>of(FallingCrate::new, MobCategory.MISC).sized(0.9F, 0.9F)
            .clientTrackingRange(16).updateInterval(2).build("falling_crate")
    );
    public static final DeferredHolder<EntityType<?>, EntityType<CraneHook>> CRANE_HOOK = ENTITY_TYPES.register(
        "crane_hook", () -> EntityType.Builder.<CraneHook>of(CraneHook::new, MobCategory.MISC).sized(0.3F, 0.3F)
            .clientTrackingRange(10).updateInterval(1).build("crane_hook")
    );
    public static final DeferredBlock<FloorHatchBlock> FLOOR_HATCH = BLOCKS.registerBlock(
        "floor_hatch", FloorHatchBlock::new, metal(MapColor.COLOR_YELLOW).noOcclusion()
    );
    public static final DeferredItem<BlockItem> FLOOR_HATCH_ITEM = ITEMS.registerSimpleBlockItem(FLOOR_HATCH);

    public static final DeferredBlock<CargoNetBlock> CARGO_NET = BLOCKS.registerBlock(
        "cargo_net", CargoNetBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> CARGO_NET_ITEM = ITEMS.registerSimpleBlockItem(CARGO_NET);
    public static final DeferredBlock<CargoFloorBlock> CARGO_FLOOR = BLOCKS.registerBlock("cargo_floor", CargoFloorBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<BallMatBlock> BALL_MAT = BLOCKS.registerBlock("ball_mat", BallMatBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredItem<BlockItem> CARGO_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(CARGO_FLOOR);
    public static final DeferredItem<BlockItem> BALL_MAT_ITEM = ITEMS.registerSimpleBlockItem(BALL_MAT);
    public static final DeferredBlock<UldContainerBlock> ULD_CONTAINER = BLOCKS.registerBlock(
        "uld_container", UldContainerBlock::new, metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredItem<BlockItem> ULD_CONTAINER_ITEM = ITEMS.registerSimpleBlockItem(ULD_CONTAINER);

    private static final SoundEvent SECRET_BOOKSHELF_OPEN_SOUND = SoundEvent.createVariableRangeEvent(
        ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "secret_bookshelf_open"));
    private static final SoundEvent SECRET_BOOKSHELF_CLOSE_SOUND = SoundEvent.createVariableRangeEvent(
        ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "secret_bookshelf_close"));
    public static final DeferredHolder<SoundEvent, SoundEvent> SECRET_BOOKSHELF_OPEN = SOUNDS.register("secret_bookshelf_open", () -> SECRET_BOOKSHELF_OPEN_SOUND);
    public static final DeferredHolder<SoundEvent, SoundEvent> SECRET_BOOKSHELF_CLOSE = SOUNDS.register("secret_bookshelf_close", () -> SECRET_BOOKSHELF_CLOSE_SOUND);
    public static final BlockSetType SECRET_BOOKSHELF_SET = BlockSetType.register(new BlockSetType(
        "skyliners_secret_bookshelf",
        true,
        true,
        false,
        BlockSetType.PressurePlateSensitivity.EVERYTHING,
        SoundType.WOOD,
        SECRET_BOOKSHELF_CLOSE_SOUND,
        SECRET_BOOKSHELF_OPEN_SOUND,
        SoundEvents.WOODEN_TRAPDOOR_CLOSE,
        SoundEvents.WOODEN_TRAPDOOR_OPEN,
        SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_OFF,
        SoundEvents.WOODEN_PRESSURE_PLATE_CLICK_ON,
        SoundEvents.WOODEN_BUTTON_CLICK_OFF,
        SoundEvents.WOODEN_BUTTON_CLICK_ON
    ));
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_PIT_PLOP = sound("ball_pit_plop");
    private static final int HINT_GLOW = 3;
    private static final int FAIRY_GLOW = 12;
    private static final int GOLDEN_GLOW = 4;
    public static final DeferredBlock<SecretBookshelfBlock> SECRET_BOOKSHELF = BLOCKS.registerBlock(
        "secret_bookshelf", SecretBookshelfBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).noOcclusion().pushReaction(PushReaction.DESTROY)
            .isValidSpawn(SkylinersRegistry::never).lightLevel(state -> state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? HINT_GLOW : 0)
    );
    public static final DeferredBlock<BallPitBlock> BALL_PIT = BLOCKS.registerBlock(
        "ball_pit", BallPitBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5F).sound(SoundType.WOOL).dynamicShape().noOcclusion()
            .isValidSpawn(SkylinersRegistry::never).isRedstoneConductor((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<LightStripBlock> FAIRY_LIGHTS = BLOCKS.registerBlock(
        "fairy_lights", LightStripBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
            .lightLevel(state -> Brightness.light(state, FAIRY_GLOW))
    );
    public static final DeferredItem<DoubleHighBlockItem> SECRET_BOOKSHELF_ITEM = ITEMS.register(
        "secret_bookshelf", () -> new DoubleHighBlockItem(SECRET_BOOKSHELF.get(), new Item.Properties())
    );
    public static final DeferredItem<BlockItem> BALL_PIT_ITEM = ITEMS.registerSimpleBlockItem(BALL_PIT);
    public static final DeferredItem<BlockItem> FAIRY_LIGHTS_ITEM = ITEMS.registerSimpleBlockItem(FAIRY_LIGHTS);
    public static final DeferredBlock<SecretPanelBlock> SECRET_PANEL = BLOCKS.registerBlock(
        "secret_panel", SecretPanelBlock::new, metal(MapColor.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<LooseRivetBlock> LOOSE_RIVET = BLOCKS.registerBlock(
        "loose_rivet", LooseRivetBlock::new, metal(MapColor.GOLD).strength(0.5F).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<DoubleHighBlockItem> SECRET_PANEL_ITEM = ITEMS.register(
        "secret_panel", () -> new DoubleHighBlockItem(SECRET_PANEL.get(), new Item.Properties())
    );
    public static final DeferredItem<BlockItem> LOOSE_RIVET_ITEM = ITEMS.registerSimpleBlockItem(LOOSE_RIVET);
    private static final int READING_GLOW = 7;
    public static final DeferredBlock<BunkBlock> BUNK = BLOCKS.registerBlock(
        "bunk", BunkBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
            .lightLevel(state -> state.getValue(BunkBlock.LIT) && state.getValue(BunkBlock.PART) == BedPart.HEAD ? READING_GLOW : 0)
    );
    public static final DeferredItem<BlockItem> BUNK_ITEM = ITEMS.registerSimpleBlockItem(BUNK);
    public static final DeferredBlock<RungLadderBlock> BUNK_LADDER = BLOCKS.registerBlock(
        "bunk_ladder", properties -> new RungLadderBlock(properties, RungLadderBlock.Kind.BUNK_LADDER),
        metal(MapColor.SNOW).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<BeanBagBlock> BEAN_BAG = BLOCKS.registerBlock(
        "bean_bag", BeanBagBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.WOOL).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> BEAN_BAG_ITEM = ITEMS.registerSimpleBlockItem(BEAN_BAG);
    private static final int DISCO_GLOW = 10;
    public static final DeferredBlock<DiscoBallBlock> DISCO_BALL = BLOCKS.registerBlock(
        "disco_ball", DiscoBallBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
            .lightLevel(state -> state.getValue(DiscoBallBlock.LIT) ? DISCO_GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiscoBallBlockEntity>> DISCO_BALL_ENTITY =
        BLOCK_ENTITIES.register("disco_ball", () -> BlockEntityType.Builder.of(DiscoBallBlockEntity::new, DISCO_BALL.get()).build(null));
    public static final DeferredItem<BlockItem> DISCO_BALL_ITEM = ITEMS.registerSimpleBlockItem(DISCO_BALL);
    public static final DeferredBlock<SuitcaseBlock> SUITCASE = BLOCKS.registerBlock(
        "suitcase", properties -> new SuitcaseBlock(properties, false), luggage(MapColor.COLOR_RED)
    );
    public static final DeferredBlock<SuitcaseBlock> GOLDEN_SUITCASE = BLOCKS.registerBlock(
        "golden_suitcase", properties -> new SuitcaseBlock(properties, true), luggage(MapColor.GOLD).lightLevel(state -> GOLDEN_GLOW)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SuitcaseBlockEntity>> SUITCASE_ENTITY =
        BLOCK_ENTITIES.register("suitcase", () -> BlockEntityType.Builder.of(SuitcaseBlockEntity::new, SUITCASE.get(), GOLDEN_SUITCASE.get()).build(null));
    public static final DeferredItem<BlockItem> SUITCASE_ITEM = ITEMS.registerSimpleBlockItem(SUITCASE);
    public static final DeferredItem<BlockItem> GOLDEN_SUITCASE_ITEM = ITEMS.registerSimpleBlockItem(GOLDEN_SUITCASE);
    public static final DeferredBlock<RubberDuckBlock> RUBBER_DUCK = BLOCKS.registerBlock(
        "rubber_duck", RubberDuckBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F).sound(SoundType.WOOL).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RubberDuckBlockEntity>> RUBBER_DUCK_ENTITY =
        BLOCK_ENTITIES.register("rubber_duck", () -> BlockEntityType.Builder.of(RubberDuckBlockEntity::new, RUBBER_DUCK.get()).build(null));
    public static final DeferredItem<BlockItem> RUBBER_DUCK_ITEM = ITEMS.registerSimpleBlockItem(RUBBER_DUCK);
    public static final DeferredHolder<SoundEvent, SoundEvent> RUBBER_DUCK_SQUEAK = sound("rubber_duck_squeak");
    public static final DeferredBlock<GiantRubberDuckBlock> GIANT_RUBBER_DUCK = BLOCKS.registerBlock(
        "giant_rubber_duck", GiantRubberDuckBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.5F).sound(SoundType.WOOL).noOcclusion().noLootTable()
            .pushReaction(PushReaction.BLOCK).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).isRedstoneConductor((state, level, pos) -> false)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GiantRubberDuckBlockEntity>> GIANT_RUBBER_DUCK_ENTITY =
        BLOCK_ENTITIES.register("giant_rubber_duck", () -> BlockEntityType.Builder.of(GiantRubberDuckBlockEntity::new, GIANT_RUBBER_DUCK.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_RUBBER_DUCK_SQUEAK = sound("giant_rubber_duck_squeak");

    public static final DeferredBlock<GalleyBlock> GALLEY = BLOCKS.registerBlock("galley", GalleyBlock::new, metal(MapColor.METAL).noOcclusion());
    public static final DeferredItem<BlockItem> GALLEY_ITEM = ITEMS.registerSimpleBlockItem(GALLEY);
    public static final DeferredHolder<EntityType<?>, EntityType<Trolley>> TROLLEY = ENTITY_TYPES.register(
        "trolley", () -> EntityType.Builder.<Trolley>of(Trolley::new, MobCategory.MISC).sized(0.8F, 1.1F)
            .clientTrackingRange(8).updateInterval(3).build("trolley")
    );
    public static final DeferredItem<TrolleyItem> TROLLEY_ITEM = ITEMS.register("trolley", () -> new TrolleyItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> CHICKEN_MEAL = ITEMS.registerSimpleItem(
        "chicken_meal", new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build())
    );
    public static final DeferredItem<Item> PASTA_MEAL = ITEMS.registerSimpleItem(
        "pasta_meal", new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.7F).build())
    );
    public static final DeferredItem<Item> PRETZELS = ITEMS.registerSimpleItem(
        "pretzels", new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).fast().build())
    );
    public static final DeferredItem<Item> ICE_CREAM = ITEMS.registerSimpleItem(
        "ice_cream", new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).fast().alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 20, 0), 1.0F).build())
    );
    public static final DeferredItem<CoffeeItem> AIRLINE_COFFEE = ITEMS.register("airline_coffee", () -> new CoffeeItem(new Item.Properties().food(
        new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60 * 20, 0), 1.0F).build()
    )));
    public static final DeferredBlock<CoffeeMachineBlock> COFFEE_MACHINE = BLOCKS.registerBlock(
        "coffee_machine", CoffeeMachineBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoffeeMachineBlockEntity>> COFFEE_MACHINE_ENTITY =
        BLOCK_ENTITIES.register("coffee_machine", () -> BlockEntityType.Builder.of(CoffeeMachineBlockEntity::new, COFFEE_MACHINE.get()).build(null));
    public static final DeferredItem<BlockItem> COFFEE_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(COFFEE_MACHINE);
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFEE_GRIND = sound("coffee_grind");
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFEE_POUR = sound("coffee_pour");
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFEE_STEAM = sound("coffee_steam");
    public static final DeferredHolder<SoundEvent, SoundEvent> COFFEE_READY = sound("coffee_ready");
    public static final DeferredItem<CoffeeItem> ESPRESSO = ITEMS.register("espresso", () -> new CoffeeItem(new Item.Properties().stacksTo(16).food(
        new FoodProperties.Builder().nutrition(1).saturationModifier(0.2F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.DIG_SPEED, 45 * 20, 0), 1.0F).build()
    )));
    public static final DeferredItem<CoffeeItem> CAPPUCCINO = ITEMS.register("cappuccino", () -> new CoffeeItem(new Item.Properties().stacksTo(16).food(
        new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45 * 20, 0), 1.0F).build()
    )));
    public static final DeferredItem<CoffeeItem> MOCHA = ITEMS.register("mocha", () -> new CoffeeItem(new Item.Properties().stacksTo(16).food(
        new FoodProperties.Builder().nutrition(4).saturationModifier(0.5F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30 * 20, 0), 1.0F)
            .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 5 * 20, 0), 1.0F).build()
    )));
    public static final DeferredItem<CoffeeItem> BABYCINO = ITEMS.register("babycino", () -> new CoffeeItem(new Item.Properties().stacksTo(16).food(
        new FoodProperties.Builder().nutrition(3).saturationModifier(0.4F).alwaysEdible()
            .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 10 * 20, 0), 1.0F).build()
    )));

    public static final DeferredHolder<EntityType<?>, EntityType<Basketball>> BASKETBALL = ENTITY_TYPES.register(
        "basketball", () -> EntityType.Builder.<Basketball>of(Basketball::new, MobCategory.MISC).sized(0.4F, 0.4F)
            .clientTrackingRange(8).updateInterval(2).build("basketball")
    );
    public static final DeferredItem<BasketballItem> BASKETBALL_ITEM = ITEMS.register("basketball", () -> new BasketballItem(new Item.Properties().stacksTo(16)));
    public static final DeferredBlock<HoopBlock> HOOP = BLOCKS.registerBlock(
        "hoop", HoopBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.CHAIN).noOcclusion()
    );
    public static final DeferredBlock<ScoreboardBlock> SCOREBOARD = BLOCKS.registerBlock(
        "scoreboard", ScoreboardBlock::new, metal(MapColor.COLOR_BLACK).lightLevel(state -> 5)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScoreboardBlockEntity>> SCOREBOARD_ENTITY =
        BLOCK_ENTITIES.register("scoreboard", () -> BlockEntityType.Builder.of(ScoreboardBlockEntity::new, SCOREBOARD.get()).build(null));
    public static final DeferredBlock<BallRackBlock> BALL_RACK = BLOCKS.registerBlock("ball_rack", BallRackBlock::new, metal(MapColor.METAL).noOcclusion());
    public static final DeferredItem<BlockItem> HOOP_ITEM = ITEMS.registerSimpleBlockItem(HOOP);
    public static final DeferredItem<BlockItem> SCOREBOARD_ITEM = ITEMS.registerSimpleBlockItem(SCOREBOARD);
    public static final DeferredItem<BlockItem> BALL_RACK_ITEM = ITEMS.registerSimpleBlockItem(BALL_RACK);
    public static final DeferredBlock<SpringboardBlock> SPRINGBOARD = BLOCKS.registerBlock(
        "springboard", SpringboardBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
    );
    public static final DeferredItem<BlockItem> SPRINGBOARD_ITEM = ITEMS.registerSimpleBlockItem(SPRINGBOARD);
    public static final DeferredBlock<GymRingsBlock> GYM_RINGS = BLOCKS.registerBlock(
        "gym_rings", GymRingsBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredItem<BlockItem> GYM_RINGS_ITEM = ITEMS.registerSimpleBlockItem(GYM_RINGS);
    public static final DeferredBlock<HideAndSeekButtonBlock> HIDE_AND_SEEK_BUTTON = BLOCKS.registerBlock(
        "hide_and_seek_button", HideAndSeekButtonBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.8F).sound(SoundType.METAL).noOcclusion()
            .lightLevel(state -> state.getValue(HideAndSeekButtonBlock.PRESSED) ? PRESSED_GLOW : 0)
    );
    public static final DeferredItem<BlockItem> HIDE_AND_SEEK_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(HIDE_AND_SEEK_BUTTON);

    public static final DeferredBlock<Block> POOL_DECK_TILE = BLOCKS.registerSimpleBlock("pool_deck_tile", poolTile(MapColor.SAND));
    public static final DeferredBlock<PoolMosaicBlock> POOL_MOSAIC = BLOCKS.registerBlock(
        "pool_mosaic", PoolMosaicBlock::new, poolTile(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.GLASS)
    );
    public static final DeferredBlock<PoolCopingBlock> POOL_COPING = BLOCKS.registerBlock("pool_coping", PoolCopingBlock::new, poolTile(MapColor.SNOW));
    public static final DeferredBlock<PoolStepsBlock> POOL_STEPS = BLOCKS.registerBlock(
        "pool_steps", properties -> new PoolStepsBlock(POOL_DECK_TILE.get().defaultBlockState(), properties), poolTile(MapColor.SAND)
    );
    public static final DeferredItem<BlockItem> POOL_DECK_TILE_ITEM = ITEMS.registerSimpleBlockItem(POOL_DECK_TILE);
    public static final DeferredItem<BlockItem> POOL_MOSAIC_ITEM = ITEMS.registerSimpleBlockItem(POOL_MOSAIC);
    public static final DeferredItem<BlockItem> POOL_COPING_ITEM = ITEMS.registerSimpleBlockItem(POOL_COPING);
    public static final DeferredItem<BlockItem> POOL_STEPS_ITEM = ITEMS.registerSimpleBlockItem(POOL_STEPS);
    public static final DeferredBlock<RungLadderBlock> POOL_LADDER = BLOCKS.registerBlock(
        "pool_ladder", properties -> new RungLadderBlock(properties, RungLadderBlock.Kind.POOL_LADDER),
        metal(MapColor.METAL).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> POOL_LADDER_ITEM = ITEMS.registerSimpleBlockItem(POOL_LADDER);
    public static final DeferredBlock<RungLadderBlock> CREW_LADDER = BLOCKS.registerBlock(
        "crew_ladder", properties -> new RungLadderBlock(properties, RungLadderBlock.Kind.CREW_LADDER),
        metal(MapColor.METAL).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> CREW_LADDER_ITEM = ITEMS.registerSimpleBlockItem(CREW_LADDER);

    public static final DeferredBlock<RungLadderBlock> WALL_BARS = BLOCKS.registerBlock(
        "wall_bars", properties -> new RungLadderBlock(properties, RungLadderBlock.Kind.WALL_BARS), gymFitting(MapColor.WOOD).sound(SoundType.LADDER)
    );
    public static final DeferredBlock<GymMatBlock> GYM_MAT = BLOCKS.registerBlock(
        "gym_mat", GymMatBlock::new, gymFitting(MapColor.COLOR_BLUE).strength(0.5F).sound(SoundType.WOOL).ignitedByLava()
    );
    public static final DeferredBlock<ClimbingRopeBlock> CLIMBING_ROPE = BLOCKS.registerBlock(
        "climbing_rope", ClimbingRopeBlock::new, gymFitting(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOL).noCollission().ignitedByLava()
    );
    public static final DeferredBlock<GlassBackboardBlock> GLASS_BACKBOARD = BLOCKS.registerBlock("glass_backboard", GlassBackboardBlock::new, glass());
    public static final DeferredBlock<GymBenchBlock> GYM_BENCH = BLOCKS.registerBlock(
        "gym_bench", GymBenchBlock::new, gymFitting(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD)
    );
    public static final DeferredItem<BlockItem> WALL_BARS_ITEM = ITEMS.registerSimpleBlockItem(WALL_BARS);
    public static final DeferredItem<BlockItem> GYM_MAT_ITEM = ITEMS.registerSimpleBlockItem(GYM_MAT);
    public static final DeferredItem<BlockItem> CLIMBING_ROPE_ITEM = ITEMS.registerSimpleBlockItem(CLIMBING_ROPE);
    public static final DeferredItem<BlockItem> GLASS_BACKBOARD_ITEM = ITEMS.registerSimpleBlockItem(GLASS_BACKBOARD);
    public static final DeferredItem<BlockItem> GYM_BENCH_ITEM = ITEMS.registerSimpleBlockItem(GYM_BENCH);

    public static final DeferredHolder<EntityType<?>, EntityType<PaperPlane>> PAPER_PLANE = ENTITY_TYPES.register(
        "paper_plane", () -> EntityType.Builder.<PaperPlane>of(PaperPlane::new, MobCategory.MISC).sized(0.4F, 0.15F)
            .clientTrackingRange(8).updateInterval(2).build("paper_plane")
    );
    public static final DeferredItem<PaperPlaneItem> PAPER_PLANE_ITEM = ITEMS.register("paper_plane", () -> new PaperPlaneItem(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<SoundEvent, SoundEvent> PAPER_PLANE_WHOOSH = sound("paper_plane_whoosh");
    public static final DeferredItem<LaserPointerItem> LASER_POINTER = ITEMS.register("laser_pointer", () -> new LaserPointerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PilotCapItem> PILOT_CAP = ITEMS.register("pilot_cap", () -> new PilotCapItem(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<SouvenirModelBlock> MODEL_AIRLINER = BLOCKS.registerBlock(
        "model_airliner", properties -> new SouvenirModelBlock(properties, SouvenirModelBlock.AIRLINER),
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> MODEL_AIRLINER_ITEM = ITEMS.registerSimpleBlockItem(MODEL_AIRLINER);
    public static final DeferredBlock<SouvenirModelBlock> MODEL_ZEPPELIN = BLOCKS.registerBlock(
        "model_zeppelin", properties -> new SouvenirModelBlock(properties, SouvenirModelBlock.ZEPPELIN),
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> MODEL_ZEPPELIN_ITEM = ITEMS.registerSimpleBlockItem(MODEL_ZEPPELIN);
    public static final DeferredBlock<SouvenirModelBlock> MODEL_ROCKET = BLOCKS.registerBlock(
        "model_rocket", properties -> new SouvenirModelBlock(properties, SouvenirModelBlock.ROCKET),
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> MODEL_ROCKET_ITEM = ITEMS.registerSimpleBlockItem(MODEL_ROCKET);
    public static final DeferredBlock<SouvenirModelBlock> MODEL_FREIGHTER = BLOCKS.registerBlock(
        "model_freighter", properties -> new SouvenirModelBlock(properties, SouvenirModelBlock.FREIGHTER),
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.5F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<BlockItem> MODEL_FREIGHTER_ITEM = ITEMS.registerSimpleBlockItem(MODEL_FREIGHTER);

    public static final DeferredBlock<SpacePosterBlock> SPACE_POSTER = BLOCKS.registerBlock(
        "space_poster", SpacePosterBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SpacePosterBlock.PAPER).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<SpacePosterItem> BLACK_HOLE_POSTER = ITEMS.register(
        "black_hole_poster", () -> new SpacePosterItem(SpacePoster.BLACK_HOLE, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> SOLAR_SYSTEM_POSTER = ITEMS.register(
        "solar_system_poster", () -> new SpacePosterItem(SpacePoster.SOLAR_SYSTEM, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> QUASAR_POSTER = ITEMS.register(
        "quasar_poster", () -> new SpacePosterItem(SpacePoster.QUASAR, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> EARTHRISE_POSTER = ITEMS.register(
        "earthrise_poster", () -> new SpacePosterItem(SpacePoster.EARTHRISE, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> AIRLINER_PAINTING = ITEMS.register(
        "airliner_painting", () -> new SpacePosterItem(SpacePoster.AIRLINER, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> ZEPPELIN_PAINTING = ITEMS.register(
        "zeppelin_painting", () -> new SpacePosterItem(SpacePoster.ZEPPELIN, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> ROCKET_PAINTING = ITEMS.register(
        "rocket_painting", () -> new SpacePosterItem(SpacePoster.ROCKET, new Item.Properties()));
    public static final DeferredItem<SpacePosterItem> FREIGHTER_PAINTING = ITEMS.register(
        "freighter_painting", () -> new SpacePosterItem(SpacePoster.FREIGHTER, new Item.Properties()));
    public static final DeferredBlock<DutyFreeCounterBlock> DUTY_FREE_COUNTER = BLOCKS.registerBlock(
        "duty_free_counter", DutyFreeCounterBlock::new, metal(MapColor.COLOR_BLUE).noOcclusion().lightLevel(state -> 5)
    );
    public static final DeferredItem<BlockItem> DUTY_FREE_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(DUTY_FREE_COUNTER);
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOP_BELL = sound("shop_bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> CASH_REGISTER = sound("cash_register");
    public static final DeferredItem<PilotHelmetItem> PILOT_HELMET = ITEMS.register("pilot_helmet", () -> new PilotHelmetItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<SoundEvent, SoundEvent> HUD_ON = sound("hud_on");
    public static final DeferredItem<SpaceHelmetItem> SPACE_HELMET = ITEMS.register("space_helmet", () -> new SpaceHelmetItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<SoundEvent, SoundEvent> SPACE_HELMET_BREATH = sound("space_helmet_breath");

    public static final DeferredBlock<SeatConsoleBlock> SEAT_CONSOLE = BLOCKS.registerBlock(
        "seat_console", properties -> new SeatConsoleBlock(properties, SeatConsoleBlock.Kind.CONSOLE), metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredBlock<SeatConsoleBlock> LOUNGE_TABLE = BLOCKS.registerBlock(
        "lounge_table", properties -> new SeatConsoleBlock(properties, SeatConsoleBlock.Kind.TABLE), metal(MapColor.WOOD).noOcclusion()
    );
    public static final DeferredItem<BlockItem> SEAT_CONSOLE_ITEM = ITEMS.registerSimpleBlockItem(SEAT_CONSOLE);
    public static final DeferredItem<BlockItem> LOUNGE_TABLE_ITEM = ITEMS.registerSimpleBlockItem(LOUNGE_TABLE);
    private static final int OVEN_GLOW = 7;
    public static final DeferredBlock<GalleyOvenBlock> GALLEY_OVEN = BLOCKS.registerBlock(
        "galley_oven", GalleyOvenBlock::new, metal(MapColor.METAL).noOcclusion().lightLevel(state -> state.getValue(GalleyOvenBlock.LIT) ? OVEN_GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GalleyOvenBlockEntity>> GALLEY_OVEN_ENTITY =
        BLOCK_ENTITIES.register("galley_oven", () -> BlockEntityType.Builder.of(GalleyOvenBlockEntity::new, GALLEY_OVEN.get()).build(null));
    public static final DeferredBlock<GalleyUnitBlock> GALLEY_STOWAGE = BLOCKS.registerBlock(
        "galley_stowage", properties -> new GalleyUnitBlock(properties, GalleyUnitBlock.Kind.STOWAGE), metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredBlock<GalleyUnitBlock> GALLEY_WORKTOP = BLOCKS.registerBlock(
        "galley_worktop", properties -> new GalleyUnitBlock(properties, GalleyUnitBlock.Kind.WORKTOP), metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GalleyUnitBlockEntity>> GALLEY_UNIT_ENTITY =
        BLOCK_ENTITIES.register("galley_unit", () -> BlockEntityType.Builder.of(GalleyUnitBlockEntity::new, GALLEY_STOWAGE.get(), GALLEY_WORKTOP.get()).build(null));
    public static final DeferredItem<BlockItem> GALLEY_OVEN_ITEM = ITEMS.registerSimpleBlockItem(GALLEY_OVEN);
    public static final DeferredItem<BlockItem> GALLEY_STOWAGE_ITEM = ITEMS.registerSimpleBlockItem(GALLEY_STOWAGE);
    public static final DeferredItem<BlockItem> GALLEY_WORKTOP_ITEM = ITEMS.registerSimpleBlockItem(GALLEY_WORKTOP);
    private static final float PLANTER_STRENGTH = 0.8F;
    public static final DeferredBlock<PlanterBlock> PLANTER = BLOCKS.registerBlock(
        "planter", PlanterBlock::new, metal(MapColor.PLANT).strength(PLANTER_STRENGTH).sound(SoundType.AZALEA).noOcclusion()
    );
    public static final DeferredItem<BlockItem> PLANTER_ITEM = ITEMS.registerSimpleBlockItem(PLANTER);
    private static final int SHELF_GLOW = 6;
    public static final DeferredBlock<BarCounterBlock> BAR_COUNTER = BLOCKS.registerBlock(
        "bar_counter", BarCounterBlock::new, metal(MapColor.SNOW).noOcclusion()
    );
    public static final DeferredBlock<BarStoolBlock> BAR_STOOL = BLOCKS.registerBlock(
        "bar_stool", BarStoolBlock::new, metal(MapColor.COLOR_RED).sound(SoundType.WOOL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredBlock<DisplayShelfBlock> BACK_BAR = BLOCKS.registerBlock(
        "back_bar", DisplayShelfBlock::new,
        metal(MapColor.COLOR_BROWN).noOcclusion().lightLevel(state -> state.getValue(DisplayShelfBlock.TIER) == DisplayShelfBlock.Tier.SHELVES ? SHELF_GLOW : 0)
    );
    public static final DeferredItem<BlockItem> BAR_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(BAR_COUNTER);
    public static final DeferredItem<BlockItem> BAR_STOOL_ITEM = ITEMS.registerSimpleBlockItem(BAR_STOOL);
    public static final DeferredItem<BlockItem> BACK_BAR_ITEM = ITEMS.registerSimpleBlockItem(BACK_BAR);
    private static final int BARTENDER_GLOW = 3;
    public static final DeferredBlock<RobotBartenderBlock> ROBOT_BARTENDER = BLOCKS.registerBlock(
        "robot_bartender", RobotBartenderBlock::new,
        metal(MapColor.SNOW).noOcclusion().lightLevel(state -> state.getValue(RobotBartenderBlock.HALF) == DoubleBlockHalf.LOWER ? BARTENDER_GLOW : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RobotBartenderBlockEntity>> ROBOT_BARTENDER_ENTITY =
        BLOCK_ENTITIES.register("robot_bartender", () -> BlockEntityType.Builder.of(RobotBartenderBlockEntity::new, ROBOT_BARTENDER.get()).build(null));
    public static final DeferredItem<BlockItem> ROBOT_BARTENDER_ITEM = ITEMS.registerSimpleBlockItem(ROBOT_BARTENDER);
    public static final DeferredHolder<SoundEvent, SoundEvent> BARTENDER_SERVO = sound("bartender_servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> BARTENDER_SHAKE = sound("bartender_shake");
    public static final DeferredHolder<SoundEvent, SoundEvent> BARTENDER_GREET = sound("bartender_greet");
    public static final DeferredHolder<SoundEvent, SoundEvent> BARTENDER_SERVE = sound("bartender_serve");
    private static final int NEBULA_FIZZ_TICKS = 60 * 20;
    private static final int ROCKET_FUEL_TICKS = 30 * 20;
    private static final int ZERO_G_FLOAT_TICKS = 30 * 20;
    private static final int SUPERNOVA_TICKS = 5 * 20;
    private static final int SUPERNOVA_STRENGTH = 1;
    private static final int MOCKTAIL_NUTRITION = 2;
    private static final float MOCKTAIL_SATURATION = 0.2F;
    private static final int MOCKTAILS_STACK = 16;
    public static final DeferredItem<MocktailItem> NEBULA_FIZZ = ITEMS.register("nebula_fizz", () -> new MocktailItem(mocktail(sip()
        .effect(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, NEBULA_FIZZ_TICKS, 0), 1.0F)), false));
    public static final DeferredItem<MocktailItem> ROCKET_FUEL = ITEMS.register("rocket_fuel", () -> new MocktailItem(mocktail(sip()
        .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ROCKET_FUEL_TICKS, 0), 1.0F)
        .effect(() -> new MobEffectInstance(MobEffects.JUMP, ROCKET_FUEL_TICKS, 0), 1.0F)), false));
    public static final DeferredItem<MocktailItem> ZERO_G_FLOAT = ITEMS.register("zero_g_float", () -> new MocktailItem(mocktail(sip()
        .effect(() -> new MobEffectInstance(MobEffects.SLOW_FALLING, ZERO_G_FLOAT_TICKS, 0), 1.0F)), false));
    public static final DeferredItem<MocktailItem> SUPERNOVA_SUNRISE = ITEMS.register("supernova_sunrise", () -> new MocktailItem(mocktail(sip()
        .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, SUPERNOVA_TICKS, SUPERNOVA_STRENGTH), 1.0F)), false));
    public static final DeferredItem<MocktailItem> MOON_MILK = ITEMS.register("moon_milk", () -> new MocktailItem(mocktail(sip()), true));
    public static final DeferredBlock<DisplayShelfBlock> DUTY_FREE_DISPLAY = BLOCKS.registerBlock(
        "duty_free_display", DisplayShelfBlock::new,
        metal(MapColor.COLOR_BLUE).noOcclusion().lightLevel(state -> state.getValue(DisplayShelfBlock.TIER) == DisplayShelfBlock.Tier.SHELVES ? SHELF_GLOW : 0)
    );
    public static final DeferredBlock<AwningBlock> AWNING = BLOCKS.registerBlock(
        "awning", AwningBlock::new, metal(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOL).noOcclusion()
    );
    public static final DeferredItem<BlockItem> DUTY_FREE_DISPLAY_ITEM = ITEMS.registerSimpleBlockItem(DUTY_FREE_DISPLAY);
    public static final DeferredItem<BlockItem> AWNING_ITEM = ITEMS.registerSimpleBlockItem(AWNING);

    public static final DeferredBlock<Block> ZEPPELIN_FABRIC = BLOCKS.registerSimpleBlock("zeppelin_fabric", fabric());
    public static final DeferredBlock<ShellBlock> ZEPPELIN_COVER = BLOCKS.registerBlock(
        "zeppelin_cover", properties -> new ShellBlock(properties, SkylinersRegistry.ZEPPELIN_FABRIC), fabric()
    );
    public static final DeferredBlock<RocketLinedCoverBlock> ROCKET_LINED_COVER = BLOCKS.registerBlock(
        "rocket_lined_cover", properties -> new RocketLinedCoverBlock(properties, SkylinersRegistry.ZEPPELIN_FABRIC), fabric()
    );
    public static final DeferredBlock<RocketLiningPanelBlock> ROCKET_LINING_PANEL = BLOCKS.registerBlock(
        "rocket_lining_panel", RocketLiningPanelBlock::new, fabric()
    );
    public static final DeferredBlock<RocketFloorBlock> ROCKET_FLOOR = BLOCKS.registerBlock("rocket_floor", RocketFloorBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<Block> ZEPPELIN_GIRDER = BLOCKS.registerSimpleBlock("zeppelin_girder", metal(MapColor.COLOR_BLUE).noOcclusion());
    public static final DeferredBlock<Block> FESTIVE_GARLAND = BLOCKS.registerSimpleBlock("festive_garland",
        BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.2F).sound(SoundType.GRASS).noOcclusion());
    public static final DeferredBlock<Block> FESTIVE_BOW = BLOCKS.registerSimpleBlock("festive_bow",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.2F).sound(SoundType.WOOL));
    public static final DeferredBlock<Block> ZEPPELIN_CATWALK = BLOCKS.registerSimpleBlock(
        "zeppelin_catwalk", metal(MapColor.METAL).noOcclusion().isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<PropellerBlock> PROPELLER = BLOCKS.registerBlock("propeller", PropellerBlock::new, metal(MapColor.METAL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PropellerBlockEntity>> PROPELLER_ENTITY =
        BLOCK_ENTITIES.register("propeller", () -> BlockEntityType.Builder.of(PropellerBlockEntity::new, PROPELLER.get()).build(null));
    public static final DeferredBlock<HelmBlock> RUDDER_WHEEL = BLOCKS.registerBlock(
        "rudder_wheel", HelmBlock::new, metal(MapColor.COLOR_BROWN).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredBlock<HelmBlock> ELEVATOR_WHEEL = BLOCKS.registerBlock(
        "elevator_wheel", HelmBlock::new, metal(MapColor.COLOR_BROWN).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredBlock<HelmBlock> TRIM_WHEEL = BLOCKS.registerBlock(
        "trim_wheel", HelmBlock::new, metal(MapColor.COLOR_BROWN).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HelmBlockEntity>> HELM_ENTITY = BLOCK_ENTITIES.register(
        "helm", () -> BlockEntityType.Builder.of(HelmBlockEntity::new, RUDDER_WHEEL.get(), ELEVATOR_WHEEL.get(), TRIM_WHEEL.get()).build(null)
    );
    public static final DeferredBlock<TelegraphBlock> ENGINE_TELEGRAPH = BLOCKS.registerBlock(
        "engine_telegraph", TelegraphBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredBlock<BurnerLeverBlock> BURNER_LEVER = BLOCKS.registerBlock(
        "burner_lever", BurnerLeverBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredBlock<LiveryBoardBlock> LIVERY_BOARD = BLOCKS.registerBlock(
        "livery_board", LiveryBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiveryBoardBlockEntity>> LIVERY_BOARD_ENTITY =
        BLOCK_ENTITIES.register("livery_board", () -> BlockEntityType.Builder.of(LiveryBoardBlockEntity::new, LIVERY_BOARD.get()).build(null));
    public static final DeferredBlock<LiverySelectorBlock> LIVERY_SELECTOR = BLOCKS.registerBlock(
        "livery_selector", LiverySelectorBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiverySelectorBlockEntity>> LIVERY_SELECTOR_ENTITY =
        BLOCK_ENTITIES.register("livery_selector", () -> BlockEntityType.Builder.of(LiverySelectorBlockEntity::new, LIVERY_SELECTOR.get()).build(null));
    public static final DeferredBlock<DomeLimitBlock> DOME_LIMIT = BLOCKS.registerBlock(
        "dome_limit", DomeLimitBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion().replaceable()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<LedStripBlock> LED_STRIP = BLOCKS.registerBlock(
        "led_strip", LedStripBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
            .lightLevel(LedStripBlock::light)
    );
    public static final DeferredBlock<LedStripLineBlock> LED_STRIP_LINE = BLOCKS.registerBlock(
        "led_strip_line", LedStripLineBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
            .lightLevel(LedStripBlock::light)
    );
    public static final DeferredBlock<LedPanelBlock> LED_PANEL = BLOCKS.registerBlock(
        "led_panel", LedPanelBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LedPanelBlockEntity>> LED_PANEL_ENTITY =
        BLOCK_ENTITIES.register("led_panel", () -> BlockEntityType.Builder.of(LedPanelBlockEntity::new, LED_PANEL.get()).build(null));
    public static final DeferredBlock<LedConsoleBlock> LED_CONSOLE = BLOCKS.registerBlock(
        "led_console", LedConsoleBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LedConsoleBlockEntity>> LED_CONSOLE_ENTITY =
        BLOCK_ENTITIES.register("led_console", () -> BlockEntityType.Builder.of(LedConsoleBlockEntity::new, LED_CONSOLE.get()).build(null));
    public static final DeferredBlock<WindowDimmerBlock> WINDOW_DIMMER = BLOCKS.registerBlock(
        "window_dimmer", WindowDimmerBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WindowDimmerBlockEntity>> WINDOW_DIMMER_ENTITY =
        BLOCK_ENTITIES.register("window_dimmer", () -> BlockEntityType.Builder.of(WindowDimmerBlockEntity::new, WINDOW_DIMMER.get()).build(null));
    public static final DeferredBlock<SnackMachineBlock> SNACK_MACHINE = BLOCKS.registerBlock(
        "snack_machine", SnackMachineBlock::new, metal(MapColor.COLOR_BLUE).noOcclusion().lightLevel(SnackMachineBlock::light)
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> SNACK_MACHINE_WHIRR = sound("snack_machine_whirr");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNACK_MACHINE_CLUNK = sound("snack_machine_clunk");
    public static final DeferredBlock<HabitatGlassBlock> HABITAT_GLASS = BLOCKS.registerBlock(
        "habitat_glass", HabitatGlassBlock::new,
        glass().lightLevel(state -> state.getValue(HabitatGlassBlock.ROW) == HabitatGlassBlock.Row.TOP ? HabitatGlassBlock.GLOW : 0)
    );
    public static final DeferredBlock<HabitatHatchBlock> HABITAT_HATCH = BLOCKS.registerBlock("habitat_hatch", HabitatHatchBlock::new, glass());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HabitatHatchBlockEntity>> HABITAT_HATCH_ENTITY =
        BLOCK_ENTITIES.register("habitat_hatch", () -> BlockEntityType.Builder.of(HabitatHatchBlockEntity::new, HABITAT_HATCH.get()).build(null));
    public static final DeferredBlock<LabInstrumentBlock> LAB_INSTRUMENT = BLOCKS.registerBlock(
        "lab_instrument", LabInstrumentBlock::new, metal(MapColor.SNOW).noOcclusion().lightLevel(LabInstrumentBlock::light)
    );
    public static final DeferredBlock<OrreryBlock> ORRERY = BLOCKS.registerBlock(
        "orrery", OrreryBlock::new, metal(MapColor.GOLD).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrreryBlockEntity>> ORRERY_ENTITY =
        BLOCK_ENTITIES.register("orrery", () -> BlockEntityType.Builder.of(OrreryBlockEntity::new, ORRERY.get()).build(null));
    public static final DeferredBlock<HabitatFloorBlock> HABITAT_FLOOR = BLOCKS.registerBlock(
        "habitat_floor", HabitatFloorBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.1F).sound(SoundType.MOSS_CARPET).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<EntityType<?>, EntityType<Tardigrade>> TARDIGRADE = ENTITY_TYPES.register(
        "tardigrade", () -> EntityType.Builder.<Tardigrade>of(Tardigrade::new, MobCategory.MISC).sized(2.6F, 3.5F).eyeHeight(2.2F)
            .clientTrackingRange(10).fireImmune().build("tardigrade")
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_MRRP = sound("tardigrade_mrrp");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_BLOOP = sound("tardigrade_bloop");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_SNORE = sound("tardigrade_snore");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_SLURP = sound("tardigrade_slurp");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_BURP = sound("tardigrade_burp");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_JUMP = sound("tardigrade_jump");
    public static final DeferredHolder<SoundEvent, SoundEvent> TARDIGRADE_RETURN = sound("tardigrade_return");
    public static final DeferredBlock<BioreactorBlock> BIOREACTOR = BLOCKS.registerBlock(
        "bioreactor", BioreactorBlock::new, glass().lightLevel(state -> BioreactorBlock.GLOW)
    );
    public static final DeferredBlock<LabGrowerBlock> HYDROPONIC_RACK = BLOCKS.registerBlock(
        "hydroponic_rack", properties -> new LabGrowerBlock(properties, LabGrowerBlock.Kind.HYDROPONIC_RACK),
        metal(MapColor.PLANT).noOcclusion().lightLevel(state -> LabGrowerBlock.RACK_GLOW)
    );
    public static final DeferredBlock<LabGrowerBlock> ALGAE_COLUMN = BLOCKS.registerBlock(
        "algae_column", properties -> new LabGrowerBlock(properties, LabGrowerBlock.Kind.ALGAE_COLUMN),
        glass().lightLevel(state -> LabGrowerBlock.COLUMN_GLOW)
    );
    public static final DeferredBlock<SampleCentrifugeBlock> SAMPLE_CENTRIFUGE = BLOCKS.registerBlock(
        "sample_centrifuge", SampleCentrifugeBlock::new,
        metal(MapColor.SNOW).noOcclusion()
            .lightLevel(state -> state.getValue(SampleCentrifugeBlock.SPINNING) ? SampleCentrifugeBlock.SPIN_GLOW : 0)
    );
    public static final DeferredBlock<LabPartitionBlock> LAB_PARTITION = BLOCKS.registerBlock("lab_partition", LabPartitionBlock::new, glass());
    public static final DeferredBlock<LabPipeBlock> LAB_PIPE = BLOCKS.registerBlock(
        "lab_pipe", LabPipeBlock::new, metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredItem<Item> LAB_GROWN_STEAK = ITEMS.registerSimpleItem(
        "lab_grown_steak", new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build())
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> BIOREACTOR_HARVEST = sound("bioreactor_harvest");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTRIFUGE_SPIN = sound("centrifuge_spin");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTRIFUGE_DING = sound("centrifuge_ding");
    public static final DeferredHolder<SoundEvent, SoundEvent> GREENHOUSE_AIR = sound("greenhouse_air");
    public static final DeferredHolder<SoundEvent, SoundEvent> GREENHOUSE_BEE = sound("greenhouse_bee");
    public static final DeferredHolder<SoundEvent, SoundEvent> POOL_WATER = sound("pool_water");
    public static final DeferredHolder<SoundEvent, SoundEvent> POOL_SLAP = sound("pool_slap");
    public static final DeferredBlock<GardenBedBlock> GARDEN_BED = BLOCKS.registerBlock(
        "garden_bed", GardenBedBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).randomTicks().strength(0.6F).sound(SoundType.WOOD).isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredItem<BlockItem> GARDEN_BED_ITEM = ITEMS.registerSimpleBlockItem(GARDEN_BED);
    public static final DeferredBlock<GrowLightBlock> GROW_LIGHT = BLOCKS.registerBlock(
        "grow_light", GrowLightBlock::new, metal(MapColor.COLOR_MAGENTA).noOcclusion().lightLevel(state -> 15)
    );
    public static final DeferredItem<BlockItem> GROW_LIGHT_ITEM = ITEMS.registerSimpleBlockItem(GROW_LIGHT);
    public static final DeferredBlock<SprinklerBlock> SPRINKLER = BLOCKS.registerBlock(
        "sprinkler", SprinklerBlock::new, metal(MapColor.WOOD).strength(1.0F, 6.0F).sound(SoundType.WOOD)
    );
    public static final DeferredItem<BlockItem> SPRINKLER_ITEM = ITEMS.registerSimpleBlockItem(SPRINKLER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SprinklerBlockEntity>> SPRINKLER_ENTITY =
        BLOCK_ENTITIES.register("sprinkler", () -> BlockEntityType.Builder.of(SprinklerBlockEntity::new, SPRINKLER.get()).build(null));
    public static final DeferredBlock<IrrigationValveBlock> IRRIGATION_VALVE = BLOCKS.registerBlock(
        "irrigation_valve", IrrigationValveBlock::new, metal(MapColor.COLOR_RED).noOcclusion()
    );
    public static final DeferredItem<BlockItem> IRRIGATION_VALVE_ITEM = ITEMS.registerSimpleBlockItem(IRRIGATION_VALVE);
    public static final DeferredHolder<SoundEvent, SoundEvent> IRRIGATION_VALVE_SOUND = sound("irrigation_valve");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPRINKLER_SPRAY = sound("sprinkler_spray");
    public static final DeferredBlock<HornCordBlock> HORN_CORD = BLOCKS.registerBlock(
        "horn_cord", HornCordBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(SoundType.WOOL).noOcclusion()
    );
    public static final DeferredBlock<FlagHalyardBlock> FLAG_HALYARD = BLOCKS.registerBlock(
        "flag_halyard", FlagHalyardBlock::new, metal(MapColor.GOLD).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlagHalyardBlockEntity>> FLAG_HALYARD_ENTITY =
        BLOCK_ENTITIES.register("flag_halyard", () -> BlockEntityType.Builder.of(FlagHalyardBlockEntity::new, FLAG_HALYARD.get()).build(null));
    public static final DeferredBlock<FlagstaffBlock> FLAGSTAFF = BLOCKS.registerBlock(
        "flagstaff", FlagstaffBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> FLAG_HALYARD_SOUND = sound("flag_halyard");
    public static final DeferredBlock<ShipsPlaqueBlock> SHIPS_PLAQUE = BLOCKS.registerBlock(
        "ships_plaque", ShipsPlaqueBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShipsPlaqueBlockEntity>> SHIPS_PLAQUE_ENTITY =
        BLOCK_ENTITIES.register("ships_plaque", () -> BlockEntityType.Builder.of(ShipsPlaqueBlockEntity::new, SHIPS_PLAQUE.get()).build(null));
    public static final DeferredBlock<TrimWinchBlock> TRIM_WINCH = BLOCKS.registerBlock(
        "trim_winch", TrimWinchBlock::new, metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrimWinchBlockEntity>> TRIM_WINCH_ENTITY =
        BLOCK_ENTITIES.register("trim_winch", () -> BlockEntityType.Builder.of(TrimWinchBlockEntity::new, TRIM_WINCH.get()).build(null));
    public static final DeferredBlock<Block> TRIM_CAR = BLOCKS.registerSimpleBlock("trim_car", metal(MapColor.COLOR_GRAY).noOcclusion());
    public static final DeferredBlock<BubbleLevelBlock> BUBBLE_LEVEL = BLOCKS.registerBlock(
        "bubble_level", BubbleLevelBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BubbleLevelBlockEntity>> BUBBLE_LEVEL_ENTITY =
        BLOCK_ENTITIES.register("bubble_level", () -> BlockEntityType.Builder.of(BubbleLevelBlockEntity::new, BUBBLE_LEVEL.get()).build(null));
    public static final DeferredBlock<TechnoDeckBlock> TECHNO_DECK = BLOCKS.registerBlock(
        "techno_deck", TechnoDeckBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).lightLevel(state -> 7).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TechnoDeckBlockEntity>> TECHNO_DECK_ENTITY =
        BLOCK_ENTITIES.register("techno_deck", () -> BlockEntityType.Builder.of(TechnoDeckBlockEntity::new, TECHNO_DECK.get()).build(null));
    public static final DeferredBlock<SecretHatchBlock> SECRET_HATCH = BLOCKS.registerBlock(
        "secret_hatch", SecretHatchBlock::new, metal(MapColor.METAL).noOcclusion().isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<SpeakerBlock> SPEAKER = BLOCKS.registerBlock(
        "speaker", SpeakerBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.WOOD)
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<Block> DANCE_FLOOR = BLOCKS.registerSimpleBlock("dance_floor",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.GLASS).isValidSpawn(SkylinersRegistry::never));
    public static final DeferredBlock<Block> CLUB_WALL = BLOCKS.registerSimpleBlock("club_wall",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.5F).sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never));
    public static final DeferredHolder<SoundEvent, SoundEvent> TECHNO_TRACK = sound("techno_track");
    public static final DeferredHolder<SoundEvent, SoundEvent> DJ_SCRATCH = sound("dj_scratch");
    public static final DeferredBlock<DrinkTapBlock> DRINK_TAP = BLOCKS.registerBlock(
        "drink_tap", DrinkTapBlock::new, metal(MapColor.METAL).noOcclusion().pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredItem<MocktailItem> STAR_FIZZ = ITEMS.register("star_fizz", () -> new MocktailItem(mocktail(sip().usingConvertsTo(Items.GLASS_BOTTLE)), false));
    public static final DeferredHolder<SoundEvent, SoundEvent> TAP_POUR = sound("tap_pour");
    public static final DeferredBlock<NeonSignBlock> NEON_SIGN = BLOCKS.registerBlock(
        "neon_sign", NeonSignBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
            .lightLevel(NeonSignBlock::glow).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> NEON_ON = sound("neon_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEON_OFF = sound("neon_off");
    public static final DeferredBlock<CocktailTableBlock> COCKTAIL_TABLE = BLOCKS.registerBlock(
        "cocktail_table", CocktailTableBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredBlock<LookoutGlassBlock> LOOKOUT_GLASS = BLOCKS.registerBlock(
        "lookout_glass", LookoutGlassBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LookoutGlassBlockEntity>> LOOKOUT_GLASS_ENTITY =
        BLOCK_ENTITIES.register("lookout_glass", () -> BlockEntityType.Builder.of(LookoutGlassBlockEntity::new, LOOKOUT_GLASS.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> LOOKOUT_BELL = sound("lookout_bell");
    public static final DeferredBlock<ScreenStandBlock> SCREEN_STAND = BLOCKS.registerBlock(
        "screen_stand", ScreenStandBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredBlock<BallastValveBlock> BALLAST_VALVE = BLOCKS.registerBlock(
        "ballast_valve", BallastValveBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BallastValveBlockEntity>> BALLAST_VALVE_ENTITY =
        BLOCK_ENTITIES.register("ballast_valve", () -> BlockEntityType.Builder.of(BallastValveBlockEntity::new, BALLAST_VALVE.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDLER_WHISTLE_SHORT = sound("handler_whistle_short");
    public static final DeferredHolder<SoundEvent, SoundEvent> HANDLER_WHISTLE_LONG = sound("handler_whistle_long");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_BALLAST = sound("water_ballast");
    public static final DeferredHolder<SoundEvent, SoundEvent> UP_SHIP_CALL = sound("up_ship_call");
    public static final DeferredBlock<SearchlightBlock> SEARCHLIGHT = BLOCKS.registerBlock(
        "searchlight", SearchlightBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> state.getValue(SearchlightBlock.LIT) ? 15 : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SearchlightBlockEntity>> SEARCHLIGHT_ENTITY =
        BLOCK_ENTITIES.register("searchlight", () -> BlockEntityType.Builder.of(SearchlightBlockEntity::new, SEARCHLIGHT.get()).build(null));
    public static final DeferredBlock<SearchlightHandleBlock> SEARCHLIGHT_HANDLE = BLOCKS.registerBlock(
        "searchlight_handle", SearchlightHandleBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SearchlightHandleBlockEntity>> SEARCHLIGHT_HANDLE_ENTITY =
        BLOCK_ENTITIES.register("searchlight_handle", () -> BlockEntityType.Builder.of(SearchlightHandleBlockEntity::new, SEARCHLIGHT_HANDLE.get()).build(null));
    public static final DeferredBlock<BoostButtonBlock> BOOST_BUTTON = BLOCKS.registerBlock(
        "boost_button",
        properties -> new BoostButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoostButtonBlockEntity>> BOOST_BUTTON_ENTITY =
        BLOCK_ENTITIES.register("boost_button", () -> BlockEntityType.Builder.of(BoostButtonBlockEntity::new, BOOST_BUTTON.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEED_BOOST = sound("speed_boost");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZEPPELIN_ENGINE = sound("zeppelin_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEGRAPH_RING = sound("telegraph_ring");
    public static final DeferredHolder<SoundEvent, SoundEvent> TELEGRAPH_ANSWER = sound("telegraph_answer");
    public static final DeferredHolder<SoundEvent, SoundEvent> HELM_NOTCH = sound("helm_notch");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONTROL_STOP = sound("control_stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRANE_RATCHET = sound("crane_ratchet");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRANE_LATCH = sound("crane_latch");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAMP_LOCK = sound("clamp_lock");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAMP_RELEASE = sound("clamp_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> CANOPY_OPEN = sound("canopy_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOUCHDOWN = sound("touchdown");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRIM_CAR_ROLL = sound("trim_car_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIN_OPEN = sound("bin_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BIN_CLOSE = sound("bin_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> SEARCHLIGHT_ON = sound("searchlight_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOOSTER_CUTOUT = sound("booster_cutout");
    public static final DeferredHolder<SoundEvent, SoundEvent> TOW_ROPE = sound("tow_rope");
    public static final DeferredHolder<SoundEvent, SoundEvent> GLASS_SQUEAK = sound("glass_squeak");
    public static final DeferredHolder<SoundEvent, SoundEvent> AUTOPILOT_OFF = sound("autopilot_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEAR_LEVER_SOUND = sound("gear_lever");
    public static final DeferredBlock<FloodlightBlock> FLOODLIGHT = BLOCKS.registerBlock(
        "floodlight", FloodlightBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(state -> state.getValue(FloodlightBlock.LIT) ? 15 : 0)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FloodlightBlockEntity>> FLOODLIGHT_ENTITY =
        BLOCK_ENTITIES.register("floodlight", () -> BlockEntityType.Builder.of(FloodlightBlockEntity::new, FLOODLIGHT.get()).build(null));
    public static final DeferredBlock<BoardingStairsButtonBlock> BOARDING_STAIRS_BUTTON = BLOCKS.registerBlock(
        "boarding_stairs_button",
        properties -> new BoardingStairsButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoardingStairsBlockEntity>> BOARDING_STAIRS_ENTITY =
        BLOCK_ENTITIES.register("boarding_stairs_button", () -> BlockEntityType.Builder.of(BoardingStairsBlockEntity::new, BOARDING_STAIRS_BUTTON.get()).build(null));
    public static final DeferredBlock<RocketStairsButtonBlock> ROCKET_STAIRS_BUTTON = BLOCKS.registerBlock(
        "rocket_stairs_button",
        properties -> new RocketStairsButtonBlock(AIRLINER, properties),
        BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketStairsBlockEntity>> ROCKET_STAIRS_ENTITY =
        BLOCK_ENTITIES.register("rocket_stairs_button", () -> BlockEntityType.Builder.of(RocketStairsBlockEntity::new, ROCKET_STAIRS_BUTTON.get()).build(null));
    public static final DeferredBlock<RocketBoostButtonBlock> ROCKET_BOOST_BUTTON = BLOCKS.registerBlock(
        "rocket_boost_button", RocketBoostButtonBlock::new, metal(MapColor.COLOR_ORANGE).noOcclusion().lightLevel(RocketBoostButtonBlock::light)
    );
    public static final DeferredBlock<RocketStabilitySwitchBlock> ROCKET_STABILITY_SWITCH = BLOCKS.registerBlock(
        "rocket_stability_switch", RocketStabilitySwitchBlock::new,
        metal(MapColor.COLOR_YELLOW).noOcclusion().lightLevel(RocketStabilitySwitchBlock::light)
    );
    public static final DeferredBlock<RocketModeKnobBlock> ROCKET_MODE_KNOB = BLOCKS.registerBlock(
        "rocket_mode_knob", RocketModeKnobBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredBlock<RocketAbortHandleBlock> ROCKET_ABORT_HANDLE = BLOCKS.registerBlock(
        "rocket_abort_handle", RocketAbortHandleBlock::new, metal(MapColor.COLOR_YELLOW).noOcclusion()
    );
    public static final DeferredBlock<RocketLaunchKeyBlock> ROCKET_LAUNCH_KEY = BLOCKS.registerBlock(
        "rocket_launch_key", RocketLaunchKeyBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketControlBlockEntity>> ROCKET_CONTROL_ENTITY =
        BLOCK_ENTITIES.register("rocket_control", () -> BlockEntityType.Builder.of(RocketControlBlockEntity::new, ROCKET_BOOST_BUTTON.get(),
            ROCKET_STABILITY_SWITCH.get(), ROCKET_MODE_KNOB.get(), ROCKET_ABORT_HANDLE.get(), ROCKET_LAUNCH_KEY.get()).build(null));
    public static final DeferredItem<BlockItem> ROCKET_BOOST_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_BOOST_BUTTON);
    public static final DeferredItem<BlockItem> ROCKET_STABILITY_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_STABILITY_SWITCH);
    public static final DeferredItem<BlockItem> ROCKET_MODE_KNOB_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_MODE_KNOB);
    public static final DeferredItem<BlockItem> ROCKET_ABORT_HANDLE_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_ABORT_HANDLE);
    public static final DeferredItem<BlockItem> ROCKET_LAUNCH_KEY_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_LAUNCH_KEY);
    public static final DeferredBlock<FrankingMachineBlock> FRANKING_MACHINE = BLOCKS.registerBlock(
        "franking_machine", FrankingMachineBlock::new, metal(MapColor.COLOR_RED).noOcclusion()
    );
    public static final DeferredBlock<MailSackBlock> MAIL_SACK = BLOCKS.registerBlock(
        "mail_sack", MailSackBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.4F).sound(SoundType.WOOL).noOcclusion()
    );
    public static final DeferredBlock<BannerCleatBlock> BANNER_CLEAT = BLOCKS.registerBlock(
        "banner_cleat", BannerCleatBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BannerCleatBlockEntity>> BANNER_CLEAT_ENTITY =
        BLOCK_ENTITIES.register("banner_cleat", () -> BlockEntityType.Builder.of(BannerCleatBlockEntity::new, BANNER_CLEAT.get()).build(null));
    public static final DeferredBlock<CraneWinchBlock> CRANE_WINCH = BLOCKS.registerBlock(
        "crane_winch", CraneWinchBlock::new, metal(MapColor.METAL).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CraneWinchBlockEntity>> CRANE_WINCH_ENTITY =
        BLOCK_ENTITIES.register("crane_winch", () -> BlockEntityType.Builder.of(CraneWinchBlockEntity::new, CRANE_WINCH.get()).build(null));
    public static final DeferredBlock<Block> FLIGHT_DECK = BLOCKS.registerSimpleBlock("flight_deck", metal(MapColor.COLOR_GRAY));
    public static final DeferredBlock<DeckLineBlock> FLIGHT_DECK_STRIPE = BLOCKS.registerBlock("flight_deck_stripe", DeckLineBlock::new, metal(MapColor.SNOW));
    public static final DeferredBlock<DeckClampBlock> DECK_CLAMP = BLOCKS.registerBlock("deck_clamp", DeckClampBlock::new, metal(MapColor.COLOR_GRAY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeckClampBlockEntity>> DECK_CLAMP_ENTITY =
        BLOCK_ENTITIES.register("deck_clamp", () -> BlockEntityType.Builder.of(DeckClampBlockEntity::new, DECK_CLAMP.get()).build(null));
    public static final DeferredBlock<CarrierLeverBlock> CARRIER_LEVER = BLOCKS.registerBlock(
        "carrier_lever", CarrierLeverBlock::new, metal(MapColor.COLOR_YELLOW).noOcclusion()
    );
    public static final DeferredBlock<SkywritingBoardBlock> SKYWRITING_BOARD = BLOCKS.registerBlock(
        "skywriting_board", SkywritingBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SkywritingBoardBlockEntity>> SKYWRITING_BOARD_ENTITY =
        BLOCK_ENTITIES.register("skywriting_board", () -> BlockEntityType.Builder.of(SkywritingBoardBlockEntity::new, SKYWRITING_BOARD.get()).build(null));
    public static final DeferredBlock<EngineRepeaterBlock> ENGINE_REPEATER = BLOCKS.registerBlock(
        "engine_repeater", EngineRepeaterBlock::new, metal(MapColor.GOLD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineRepeaterBlockEntity>> ENGINE_REPEATER_ENTITY =
        BLOCK_ENTITIES.register("engine_repeater", () -> BlockEntityType.Builder.of(EngineRepeaterBlockEntity::new, ENGINE_REPEATER.get()).build(null));
    public static final DeferredBlock<PictureBoardBlock> PICTURE_BOARD = BLOCKS.registerBlock(
        "picture_board", PictureBoardBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PictureBoardBlockEntity>> PICTURE_BOARD_ENTITY =
        BLOCK_ENTITIES.register("picture_board", () -> BlockEntityType.Builder.of(PictureBoardBlockEntity::new, PICTURE_BOARD.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZEPPELIN_HORN = sound("zeppelin_horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZEPPELIN_HORN_ECHO = sound("zeppelin_horn_echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZEPPELIN_HULL = sound("zeppelin_hull");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZEPPELIN_CREAK = sound("zeppelin_creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_CRUNCH = sound("impact_crunch");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_GROAN = sound("impact_groan");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_THUD = sound("impact_thud");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_SCRAPE = sound("impact_scrape");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_BOLT = sound("impact_bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_ROCKET = sound("impact_rocket");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLEIGH_BELLS = sound("sleigh_bells");
    public static final DeferredItem<BlockItem> ZEPPELIN_FABRIC_ITEM = ITEMS.registerSimpleBlockItem(ZEPPELIN_FABRIC);
    public static final DeferredItem<BlockItem> ZEPPELIN_GIRDER_ITEM = ITEMS.registerSimpleBlockItem(ZEPPELIN_GIRDER);
    public static final DeferredItem<BlockItem> ZEPPELIN_CATWALK_ITEM = ITEMS.registerSimpleBlockItem(ZEPPELIN_CATWALK);
    public static final DeferredItem<BlockItem> PROPELLER_ITEM = ITEMS.registerSimpleBlockItem(PROPELLER);
    public static final DeferredItem<BlockItem> RUDDER_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(RUDDER_WHEEL);
    public static final DeferredItem<BlockItem> ELEVATOR_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(ELEVATOR_WHEEL);
    public static final DeferredItem<BlockItem> ENGINE_TELEGRAPH_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_TELEGRAPH);
    public static final DeferredItem<BlockItem> BURNER_LEVER_ITEM = ITEMS.registerSimpleBlockItem(BURNER_LEVER);
    public static final DeferredItem<BlockItem> HORN_CORD_ITEM = ITEMS.registerSimpleBlockItem(HORN_CORD);
    public static final DeferredItem<BlockItem> LIVERY_BOARD_ITEM = ITEMS.registerSimpleBlockItem(LIVERY_BOARD);
    public static final DeferredItem<BlockItem> LIVERY_SELECTOR_ITEM = ITEMS.registerSimpleBlockItem(LIVERY_SELECTOR);
    public static final DeferredItem<BlockItem> FLAG_HALYARD_ITEM = ITEMS.registerSimpleBlockItem(FLAG_HALYARD);
    public static final DeferredItem<BlockItem> FLAGSTAFF_ITEM = ITEMS.registerSimpleBlockItem(FLAGSTAFF);
    public static final DeferredItem<BlockItem> SHIPS_PLAQUE_ITEM = ITEMS.registerSimpleBlockItem(SHIPS_PLAQUE);
    public static final DeferredItem<BlockItem> PICTURE_BOARD_ITEM = ITEMS.registerSimpleBlockItem(PICTURE_BOARD);
    public static final DeferredItem<BlockItem> ENGINE_REPEATER_ITEM = ITEMS.registerSimpleBlockItem(ENGINE_REPEATER);
    public static final DeferredItem<BlockItem> TRIM_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(TRIM_WHEEL);
    public static final DeferredItem<BlockItem> TECHNO_DECK_ITEM = ITEMS.registerSimpleBlockItem(TECHNO_DECK);
    public static final DeferredItem<BlockItem> SECRET_HATCH_ITEM = ITEMS.registerSimpleBlockItem(SECRET_HATCH);
    public static final DeferredItem<BlockItem> SPEAKER_ITEM = ITEMS.registerSimpleBlockItem(SPEAKER);
    public static final DeferredItem<BlockItem> DANCE_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(DANCE_FLOOR);
    public static final DeferredItem<BlockItem> CLUB_WALL_ITEM = ITEMS.registerSimpleBlockItem(CLUB_WALL);
    public static final DeferredItem<BlockItem> DRINK_TAP_ITEM = ITEMS.registerSimpleBlockItem(DRINK_TAP);
    public static final DeferredItem<BlockItem> NEON_SIGN_ITEM = ITEMS.registerSimpleBlockItem(NEON_SIGN);
    public static final DeferredItem<BlockItem> COCKTAIL_TABLE_ITEM = ITEMS.registerSimpleBlockItem(COCKTAIL_TABLE);
    public static final DeferredItem<BlockItem> LOOKOUT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(LOOKOUT_GLASS);
    public static final DeferredItem<BlockItem> SCREEN_STAND_ITEM = ITEMS.registerSimpleBlockItem(SCREEN_STAND);
    public static final DeferredItem<BlockItem> BALLAST_VALVE_ITEM = ITEMS.registerSimpleBlockItem(BALLAST_VALVE);
    public static final DeferredItem<BlockItem> SEARCHLIGHT_ITEM = ITEMS.registerSimpleBlockItem(SEARCHLIGHT);
    public static final DeferredItem<BlockItem> FLOODLIGHT_ITEM = ITEMS.registerSimpleBlockItem(FLOODLIGHT);
    public static final DeferredItem<BlockItem> SEARCHLIGHT_HANDLE_ITEM = ITEMS.registerSimpleBlockItem(SEARCHLIGHT_HANDLE);
    public static final DeferredItem<BlockItem> SKYWRITING_BOARD_ITEM = ITEMS.registerSimpleBlockItem(SKYWRITING_BOARD);
    public static final DeferredItem<BlockItem> FRANKING_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(FRANKING_MACHINE);
    public static final DeferredItem<MailSackItem> MAIL_SACK_ITEM = ITEMS.register("mail_sack", () -> new MailSackItem(MAIL_SACK.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> BANNER_CLEAT_ITEM = ITEMS.registerSimpleBlockItem(BANNER_CLEAT);
    public static final DeferredItem<BlockItem> CRANE_WINCH_ITEM = ITEMS.registerSimpleBlockItem(CRANE_WINCH);
    public static final DeferredItem<BlockItem> FLIGHT_DECK_ITEM = ITEMS.registerSimpleBlockItem(FLIGHT_DECK);
    public static final DeferredItem<BlockItem> FLIGHT_DECK_STRIPE_ITEM = ITEMS.registerSimpleBlockItem(FLIGHT_DECK_STRIPE);
    public static final DeferredItem<BlockItem> DECK_CLAMP_ITEM = ITEMS.registerSimpleBlockItem(DECK_CLAMP);
    public static final DeferredItem<BlockItem> CARRIER_LEVER_ITEM = ITEMS.registerSimpleBlockItem(CARRIER_LEVER);
    public static final DeferredItem<BlockItem> BOARDING_STAIRS_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(BOARDING_STAIRS_BUTTON);
    public static final DeferredItem<BlockItem> ROCKET_STAIRS_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_STAIRS_BUTTON);
    public static final DeferredItem<BlockItem> BOOST_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(BOOST_BUTTON);
    public static final DeferredItem<BlockItem> TRIM_WINCH_ITEM = ITEMS.registerSimpleBlockItem(TRIM_WINCH);
    public static final DeferredItem<BlockItem> TRIM_CAR_ITEM = ITEMS.registerSimpleBlockItem(TRIM_CAR);
    public static final DeferredItem<BlockItem> BUBBLE_LEVEL_ITEM = ITEMS.registerSimpleBlockItem(BUBBLE_LEVEL);
    public static final DeferredItem<ChristeningBottleItem> CHRISTENING_BOTTLE = ITEMS.register(
        "christening_bottle", () -> new ChristeningBottleItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON))
    );
    public static final DeferredItem<BlockItem> FESTIVE_GARLAND_ITEM = ITEMS.registerSimpleBlockItem(FESTIVE_GARLAND);
    public static final DeferredItem<BlockItem> FESTIVE_BOW_ITEM = ITEMS.registerSimpleBlockItem(FESTIVE_BOW);

    public static final DeferredItem<AirframeBlueprintItem> AIRLINER_BLUEPRINT = ITEMS.register(
        "airliner_blueprint", () -> new AirframeBlueprintItem(() -> AirframeLayout.create(SkylinersConfig.SCALE.get(), false),
            () -> MODEL_AIRLINER.get().defaultBlockState(), AIRLINER_MODEL_MIDDLE, "item.skyliners.airliner_blueprint.tooltip",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> FURNISHED_AIRLINER_BLUEPRINT = ITEMS.register(
        "furnished_airliner_blueprint", () -> new AirframeBlueprintItem(() -> AirframeLayout.create(SkylinersConfig.SCALE.get(), true),
            () -> MODEL_AIRLINER.get().defaultBlockState(), AIRLINER_MODEL_MIDDLE, "item.skyliners.furnished_airliner_blueprint.tooltip",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> ZEPPELIN_BLUEPRINT = ITEMS.register(
        "zeppelin_blueprint", () -> new AirframeBlueprintItem(() -> fullZeppelin(ZeppelinOptions.PLAIN), () -> MODEL_ZEPPELIN.get().defaultBlockState(),
            ZEPPELIN_MODEL_MIDDLE, "item.skyliners.zeppelin_blueprint.tooltip", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> FURNISHED_ZEPPELIN_BLUEPRINT = ITEMS.register(
        "furnished_zeppelin_blueprint", () -> new AirframeBlueprintItem(() -> fullZeppelin(ZeppelinOptions.FURNISHED),
            () -> MODEL_ZEPPELIN.get().defaultBlockState(), ZEPPELIN_MODEL_MIDDLE, "item.skyliners.furnished_zeppelin_blueprint.tooltip",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> FESTIVE_ZEPPELIN_BLUEPRINT = ITEMS.register(
        "festive_zeppelin_blueprint", () -> new AirframeBlueprintItem(() -> fullZeppelin(ZeppelinOptions.FESTIVE),
            () -> MODEL_ZEPPELIN.get().defaultBlockState(), ZEPPELIN_MODEL_MIDDLE, "item.skyliners.festive_zeppelin_blueprint.tooltip",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> HALF_ZEPPELIN_BLUEPRINT = halfZeppelinBlueprint("half_zeppelin_blueprint", ZeppelinOptions.PLAIN);
    public static final DeferredItem<AirframeBlueprintItem> HALF_FURNISHED_ZEPPELIN_BLUEPRINT =
        halfZeppelinBlueprint("half_furnished_zeppelin_blueprint", ZeppelinOptions.FURNISHED);
    public static final DeferredItem<AirframeBlueprintItem> HALF_FESTIVE_ZEPPELIN_BLUEPRINT =
        halfZeppelinBlueprint("half_festive_zeppelin_blueprint", ZeppelinOptions.FESTIVE);
    public static final DeferredItem<RocketBlueprintItem> ROCKET_BLUEPRINT = ITEMS.register(
        "rocket_blueprint", () -> new RocketBlueprintItem(RocketLayout::create, () -> MODEL_ROCKET.get().defaultBlockState(), ROCKET_MODEL_MIDDLE,
            "item.skyliners.rocket_blueprint.tooltip", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<AirframeBlueprintItem> FREIGHTER_BLUEPRINT = ITEMS.register(
        "freighter_blueprint", () -> new AirframeBlueprintItem(FreighterLayout::create, () -> MODEL_FREIGHTER.get().defaultBlockState(),
            FREIGHTER_MODEL_MIDDLE, "item.skyliners.freighter_blueprint.tooltip", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<LaunchPadBlueprintItem> LAUNCH_PAD_BLUEPRINT = ITEMS.register(
        "launch_pad_blueprint", () -> new LaunchPadBlueprintItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );

    public static final DeferredBlock<LaunchPadGrateBlock> LAUNCH_PAD_GRATE = BLOCKS.registerBlock(
        "launch_pad_grate", LaunchPadGrateBlock::new, metal(MapColor.METAL).noOcclusion().isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<LaunchPadHubBlock> LAUNCH_PAD_HUB = BLOCKS.registerBlock(
        "launch_pad_hub", LaunchPadHubBlock::new, metal(MapColor.COLOR_YELLOW)
    );
    public static final DeferredItem<BlockItem> LAUNCH_PAD_HUB_ITEM = ITEMS.registerSimpleBlockItem(LAUNCH_PAD_HUB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchPadBlockEntity>> LAUNCH_PAD_HUB_ENTITY =
        BLOCK_ENTITIES.register("launch_pad_hub", () -> BlockEntityType.Builder.of(LaunchPadBlockEntity::new, LAUNCH_PAD_HUB.get()).build(null));

    public static final DeferredItem<ControlTowerBlueprintItem> CONTROL_TOWER_BLUEPRINT = ITEMS.register(
        "control_tower_blueprint", () -> new ControlTowerBlueprintItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );
    public static final DeferredItem<RunwayBlueprintItem> RUNWAY_BLUEPRINT = ITEMS.register(
        "runway_blueprint", () -> new RunwayBlueprintItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
    );

    private static Layout fullZeppelin(ZeppelinOptions options) {
        return ZeppelinLayout.create(options.sized(ZeppelinSize.buildable(ZeppelinSize.FULL)));
    }

    private static DeferredItem<AirframeBlueprintItem> halfZeppelinBlueprint(String name, ZeppelinOptions options) {
        return ITEMS.register(name, () -> new AirframeBlueprintItem(() -> ZeppelinLayout.create(options.sized(ZeppelinSize.HALF)),
            () -> MODEL_ZEPPELIN.get().defaultBlockState(), ZEPPELIN_MODEL_MIDDLE, "item.skyliners." + name + ".tooltip",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    }

    public static final DeferredBlock<ShelfUnitBlock> SHELF_UNIT = BLOCKS.registerBlock(
        "shelf_unit", ShelfUnitBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
    );
    public static final DeferredBlock<PalletRackBlock> PALLET_RACK = BLOCKS.registerBlock(
        "pallet_rack", PalletRackBlock::new, metal(MapColor.COLOR_BLUE).noOcclusion()
    );
    public static final DeferredBlock<AirlockPanelBlock> AIRLOCK_PANEL = BLOCKS.registerBlock(
        "airlock_panel", AirlockPanelBlock::new, metal(MapColor.METAL).noOcclusion().lightLevel(AirlockPanelBlock::glow)
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> AIRLOCK_CYCLE = sound("airlock_cycle");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIRLOCK_CLEAR = sound("airlock_clear");
    public static final DeferredBlock<AirlockDoorBlock> AIRLOCK_DOOR = BLOCKS.registerBlock(
        "airlock_door", AirlockDoorBlock::new, metal(MapColor.SNOW).noOcclusion().noLootTable().isValidSpawn(SkylinersRegistry::never)
            .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<ParcelScannerBlock> PARCEL_SCANNER = BLOCKS.registerBlock(
        "parcel_scanner", ParcelScannerBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion().lightLevel(ParcelScannerBlock::glow)
    );
    public static final DeferredHolder<SoundEvent, SoundEvent> SCANNER_SWEEP = sound("scanner_sweep");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCANNER_PASS = sound("scanner_pass");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCANNER_FAIL = sound("scanner_fail");
    public static final DeferredBlock<GalleyFridgeBlock> GALLEY_FRIDGE = BLOCKS.registerBlock(
        "galley_fridge", GalleyFridgeBlock::new, metal(MapColor.METAL).noOcclusion().lightLevel(GalleyFridgeBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GalleyFridgeBlockEntity>> GALLEY_FRIDGE_ENTITY =
        BLOCK_ENTITIES.register("galley_fridge", () -> BlockEntityType.Builder.of(GalleyFridgeBlockEntity::new, GALLEY_FRIDGE.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> FRIDGE_OPEN = sound("fridge_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> FRIDGE_CLOSE = sound("fridge_close");
    public static final DeferredBlock<WaveMachineBlock> WAVE_MACHINE = BLOCKS.registerBlock(
        "wave_machine", WaveMachineBlock::new, metal(MapColor.SNOW).noOcclusion().lightLevel(WaveMachineBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaveMachineBlockEntity>> WAVE_MACHINE_ENTITY =
        BLOCK_ENTITIES.register("wave_machine", () -> BlockEntityType.Builder.of(WaveMachineBlockEntity::new, WAVE_MACHINE.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> WAVE_SURGE = sound("wave_surge");
    public static final DeferredBlock<FogMachineBlock> FOG_MACHINE = BLOCKS.registerBlock(
        "fog_machine", FogMachineBlock::new, metal(MapColor.COLOR_BLACK).noOcclusion().lightLevel(FogMachineBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FogMachineBlockEntity>> FOG_MACHINE_ENTITY =
        BLOCK_ENTITIES.register("fog_machine", () -> BlockEntityType.Builder.of(FogMachineBlockEntity::new, FOG_MACHINE.get()).build(null));
    public static final DeferredHolder<SoundEvent, SoundEvent> FOG_HISS = sound("fog_hiss");

    public static final DeferredBlock<RoverHatchBlock> ROVER_HATCH = BLOCKS.registerBlock(
        "rover_hatch", RoverHatchBlock::new, metal(MapColor.SNOW).noOcclusion().isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false)
    );
    public static final DeferredBlock<RoverPlatformBlock> ROVER_PLATFORM = BLOCKS.registerBlock(
        "rover_platform", SableFlight::roverPlatform,
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(ONLY_EVER_PLACED, 3600000.0F).noLootTable().noOcclusion()
            .sound(SoundType.METAL).isValidSpawn(SkylinersRegistry::never).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).pushReaction(PushReaction.BLOCK)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoverBayBlockEntity>> ROVER_BAY_ENTITY =
        BLOCK_ENTITIES.register("rover_bay", () -> BlockEntityType.Builder.of(RoverBayBlockEntity::new, ROVER_HATCH.get()).build(null));
    public static final DeferredBlock<RoverPanelBlock> ROVER_PANEL = BLOCKS.registerBlock(
        "rover_panel", RoverPanelBlock::new, metal(MapColor.COLOR_GRAY).noOcclusion().lightLevel(RoverPanelBlock::glow)
    );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoverPanelBlockEntity>> ROVER_PANEL_ENTITY =
        BLOCK_ENTITIES.register("rover_panel", () -> BlockEntityType.Builder.of(RoverPanelBlockEntity::new, ROVER_PANEL.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<Rover>> ROVER = ENTITY_TYPES.register(
        "rover", () -> EntityType.Builder.<Rover>of(Rover::new, MobCategory.MISC).sized(2.5F, 1.5F).fireImmune()
            .clientTrackingRange(10).updateInterval(1).build("rover")
    );
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> ROVER_PAIRING = DATA_COMPONENTS.registerComponentType(
        "rover_pairing", builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC)
    );
    public static final DeferredItem<RoverRemoteItem> ROVER_REMOTE = ITEMS.register("rover_remote", () -> new RoverRemoteItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<SoundEvent, SoundEvent> ROVER_MOTOR = sound("rover_motor");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROVER_START = sound("rover_start");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROVER_STOP = sound("rover_stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROVER_HORN = sound("rover_horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> ROVER_RANGE = sound("rover_range");

    public static final DeferredItem<BlockItem> SNACK_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(SNACK_MACHINE);
    public static final DeferredItem<BlockItem> GALLEY_FRIDGE_ITEM = ITEMS.registerSimpleBlockItem(GALLEY_FRIDGE);
    public static final DeferredItem<BlockItem> SHELF_UNIT_ITEM = ITEMS.registerSimpleBlockItem(SHELF_UNIT);
    public static final DeferredItem<BlockItem> PALLET_RACK_ITEM = ITEMS.registerSimpleBlockItem(PALLET_RACK);
    public static final DeferredItem<BlockItem> PARCEL_SCANNER_ITEM = ITEMS.registerSimpleBlockItem(PARCEL_SCANNER);
    public static final DeferredItem<BlockItem> AIRLOCK_PANEL_ITEM = ITEMS.registerSimpleBlockItem(AIRLOCK_PANEL);
    public static final DeferredItem<BlockItem> FOG_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(FOG_MACHINE);
    public static final DeferredItem<BlockItem> WAVE_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(WAVE_MACHINE);
    public static final DeferredItem<BlockItem> BUNK_LADDER_ITEM = ITEMS.registerSimpleBlockItem(BUNK_LADDER);
    public static final DeferredItem<BlockItem> ORRERY_ITEM = ITEMS.registerSimpleBlockItem(ORRERY);
    public static final DeferredItem<BlockItem> GIANT_RUBBER_DUCK_ITEM = ITEMS.registerSimpleBlockItem(GIANT_RUBBER_DUCK);
    public static final DeferredItem<BlockItem> LAV_ICE_ITEM = ITEMS.registerSimpleBlockItem(LAV_ICE);
    public static final DeferredItem<BlockItem> BIOREACTOR_ITEM = ITEMS.registerSimpleBlockItem(BIOREACTOR);
    public static final DeferredItem<BlockItem> HYDROPONIC_RACK_ITEM = ITEMS.registerSimpleBlockItem(HYDROPONIC_RACK);
    public static final DeferredItem<BlockItem> ALGAE_COLUMN_ITEM = ITEMS.registerSimpleBlockItem(ALGAE_COLUMN);
    public static final DeferredItem<BlockItem> SAMPLE_CENTRIFUGE_ITEM = ITEMS.registerSimpleBlockItem(SAMPLE_CENTRIFUGE);
    public static final DeferredItem<BlockItem> LAB_INSTRUMENT_ITEM = ITEMS.registerSimpleBlockItem(LAB_INSTRUMENT);
    public static final DeferredItem<BlockItem> LAB_PARTITION_ITEM = ITEMS.registerSimpleBlockItem(LAB_PARTITION);
    public static final DeferredItem<BlockItem> LAB_PIPE_ITEM = ITEMS.registerSimpleBlockItem(LAB_PIPE);
    public static final DeferredItem<BlockItem> HABITAT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(HABITAT_GLASS);
    public static final DeferredItem<BlockItem> HABITAT_HATCH_ITEM = ITEMS.registerSimpleBlockItem(HABITAT_HATCH);
    public static final DeferredItem<BlockItem> HABITAT_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(HABITAT_FLOOR);
    public static final DeferredItem<BlockItem> LED_STRIP_ITEM = ITEMS.registerSimpleBlockItem("led_strip", LED_STRIP_LINE);
    public static final DeferredItem<BlockItem> LED_PANEL_ITEM = ITEMS.registerSimpleBlockItem(LED_PANEL);
    public static final DeferredItem<BlockItem> LED_CONSOLE_ITEM = ITEMS.registerSimpleBlockItem(LED_CONSOLE);
    public static final DeferredItem<BlockItem> WINDOW_DIMMER_ITEM = ITEMS.registerSimpleBlockItem(WINDOW_DIMMER);
    public static final DeferredItem<BlockItem> LIFT_MACHINE_ITEM = ITEMS.registerSimpleBlockItem(LIFT_MACHINE);
    public static final DeferredItem<BlockItem> LIFT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(LIFT_DOOR);
    public static final DeferredItem<BlockItem> LIFT_BOARD_ITEM = ITEMS.registerSimpleBlockItem(LIFT_BOARD);
    public static final DeferredItem<BlockItem> LIFT_CALL_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(LIFT_CALL_BUTTON);

    public record TabSection(String name, List<? extends Supplier<? extends Item>> items) {
    }

    public static final List<TabSection> TAB_SECTIONS = List.of(
        new TabSection("blueprints", List.of(
            AIRLINER_BLUEPRINT, FURNISHED_AIRLINER_BLUEPRINT, ZEPPELIN_BLUEPRINT, FURNISHED_ZEPPELIN_BLUEPRINT, FESTIVE_ZEPPELIN_BLUEPRINT,
            HALF_ZEPPELIN_BLUEPRINT, HALF_FURNISHED_ZEPPELIN_BLUEPRINT, HALF_FESTIVE_ZEPPELIN_BLUEPRINT, ROCKET_BLUEPRINT, LAUNCH_PAD_BLUEPRINT, FREIGHTER_BLUEPRINT,
            CONTROL_TOWER_BLUEPRINT, RUNWAY_BLUEPRINT
        )),
        new TabSection("airframe", List.of(
            AIRFRAME_PANEL_ITEM, AIRFRAME_FAIRING_ITEM, LIVERY_PANEL_ITEM, CABIN_WINDOW_ITEM, COCKPIT_WINDOW_ITEM, CABIN_FLOOR_ITEM,
            AIRLINER_DOOR_ITEM, FLOOR_HATCH_ITEM, ENGINE_INTAKE_ITEM, LANDING_GEAR_ITEM, LANDING_GEAR_TIRE_ITEM, GEAR_BAY_ITEM
        )),
        new TabSection("zeppelin", List.of(
            ZEPPELIN_FABRIC_ITEM, ZEPPELIN_GIRDER_ITEM, ZEPPELIN_CATWALK_ITEM, PROPELLER_ITEM
        )),
        new TabSection("rocket", List.of(
            STEEL_GIRDER_ITEM, LIFT_GLASS_ITEM, OVAL_WINDOW_ITEM, WINDOW_DIMMER_ITEM, LIFT_MACHINE_ITEM, LIFT_DOOR_ITEM, LIFT_BOARD_ITEM,
            LIFT_CALL_BUTTON_ITEM, LAUNCH_PAD_HUB_ITEM
        )),
        new TabSection("freighter", List.of(
            PADDED_BULKHEAD_ITEM,
            PORTHOLE_ITEM,
            ENGINE_GRILLE_ITEM,
            DECK_ROBOT_ITEM,
            RAMP_BUTTON_ITEM,
            LASER_CROSSBOW,
            LASER_CANNON_ITEM,
            SATELLITE_DISH_ITEM,
            BIG_SATELLITE_DISH_ITEM,
            ANTENNA_MAST_ITEM,
            SENSOR_DOME_ITEM,
            HEAT_SINK_ITEM,
            EXHAUST_VENT_ITEM,
            VENT_GRILLE_ITEM,
            HULL_MACHINERY_ITEM,
            HULL_FLOODLIGHT_ITEM,
            FREIGHTER_COVER_ITEM,
            HULL_PLATE_DARK_ITEM,
            HULL_PLATE_RIVETED_ITEM,
            HULL_PLATE_PATCHED_ITEM,
            HAZARD_PLATE_ITEM,
            HULL_LIGHT_BAND_ITEM,
            HULL_LIGHT_STRIP_ITEM,
            BANDSTAND_ITEM,
            SPOOKIE_HAMMOCK_ITEM,
            ENGINE_GRATING_ITEM,
            JUMP_DRIVE_ITEM,
            BREAKER_BOARD_ITEM,
            COOLANT_VALVE_ITEM,
            CROSSBOW_RACK_ITEM,
            STICKER_MAP_ITEM,
            REPAIR_BOARD_ITEM,
            FAULT_PANEL_ITEM,
            LEAKY_PIPE_ITEM,
            SPANNER,
            TRACTOR_BEAM_ITEM,
            BEAM_PAD_ITEM,
            GRAVITY_SWITCH_ITEM,
            CONSOLE_READOUTS_ITEM,
            CONSOLE_SCANNER_ITEM,
            CONSOLE_ENGINES_ITEM,
            CONSOLE_SWITCHES_ITEM,
            CONSOLE_BOOST_ITEM,
            CONSOLE_JUMP_ITEM,
            CONSOLE_CLIMB_ITEM,
            CONSOLE_SLAM_ITEM,
            CONSOLE_SPIN_ITEM,
            FLOOR_WINDOW_ITEM,
            FLOOR_WINDOW_PANEL_ITEM,
            BEACH_SAND_ITEM,
            POTTED_PALM_ITEM,
            PARASOL_ITEM,
            SUN_LOUNGER_ITEM,
            TIKI_TORCH_ITEM,
            CREW_LADDER_ITEM,
            BOWLING_BALL_ITEM,
            BOWLING_PIN_ITEM,
            BOWLING_LANE_ITEM,
            BALL_RETURN_ITEM
        )),
        new TabSection("flight_deck", List.of(
            AUTOPILOT_ITEM, PILOT_SEAT_ITEM, THRUST_LEVER_ITEM, INSTRUMENT_PANEL_ITEM, FLIGHT_DISPLAY_ITEM, TAIL_CAMERA_DISPLAY_ITEM, FLIGHT_MAP_ITEM,
            TILLER_ITEM, PARKING_BRAKE_ITEM, GEAR_LEVER_ITEM, HANDSET_ITEM, ANNOUNCEMENT_PANEL_ITEM, SEATBELT_SWITCH_ITEM, CABIN_LIGHTS_ITEM,
            WINDOW_SHADES_ITEM
        )),
        new TabSection("rocket_cockpit", List.of(
            ROCKET_BOOST_BUTTON_ITEM, ROCKET_STABILITY_SWITCH_ITEM, ROCKET_MODE_KNOB_ITEM, ROCKET_ABORT_HANDLE_ITEM, ROCKET_LAUNCH_KEY_ITEM
        )),
        new TabSection("doors", List.of(
            DOOR_BUTTON_ITEM, AIRSTAIR_CONTROLLER_ITEM, AIRSTAIR_BUTTON_ITEM, AIRSTAIR_CALL_BUTTON_ITEM, SLIDE_CONTROL_ITEM,
            BOARDING_STAIRS_BUTTON_ITEM, ROCKET_STAIRS_BUTTON_ITEM, AIRLOCK_PANEL_ITEM
        )),
        new TabSection("control_car", List.of(
            RUDDER_WHEEL_ITEM, ELEVATOR_WHEEL_ITEM, TRIM_WHEEL_ITEM, ENGINE_TELEGRAPH_ITEM, ENGINE_REPEATER_ITEM, BURNER_LEVER_ITEM,
            BOOST_BUTTON_ITEM, HORN_CORD_ITEM, BALLAST_VALVE_ITEM, TRIM_WINCH_ITEM, TRIM_CAR_ITEM, BUBBLE_LEVEL_ITEM, LOOKOUT_GLASS_ITEM,
            SEARCHLIGHT_HANDLE_ITEM, SEARCHLIGHT_ITEM
        )),
        new TabSection("crew_kit", List.of(
            PILOT_HELMET, PILOT_CAP, SPACE_HELMET, CREW_LOCKER_ITEM
        )),
        new TabSection("drops", List.of(
            PARACHUTE, PARACHUTE_RACK_ITEM, JUMP_LIGHT_ITEM, JUMP_SWITCH_ITEM, LANDING_TARGET_ITEM, SIGNAL_FLARE_ITEM, PAPER_PLANE_ITEM,
            PAPER_PLANE_BOX_ITEM, CARGO_CRATE_ITEM, DROP_BAY_ITEM, DROP_RELEASE_ITEM
        )),
        new TabSection("gadgets", List.of(
            SELF_DESTRUCT_BUTTON_ITEM, LASER_SWITCH_ITEM, LASER_TURRET_ITEM, LASER_POINTER, ROVER_REMOTE
        )),
        new TabSection("zeppelin_extras", List.of(
            CHRISTENING_BOTTLE, SHIPS_PLAQUE_ITEM, FLAG_HALYARD_ITEM, FLAGSTAFF_ITEM, LIVERY_BOARD_ITEM, LIVERY_SELECTOR_ITEM, PICTURE_BOARD_ITEM,
            SKYWRITING_BOARD_ITEM, BANNER_CLEAT_ITEM, FRANKING_MACHINE_ITEM, MAIL_SACK_ITEM, CRANE_WINCH_ITEM, FLIGHT_DECK_ITEM,
            FLIGHT_DECK_STRIPE_ITEM, DECK_CLAMP_ITEM, CARRIER_LEVER_ITEM
        )),
        new TabSection("seats", List.of(
            ECONOMY_SEAT_ITEM, BUSINESS_SEAT_ITEM, SEAT_CONSOLE_ITEM, PASSENGER_SCREEN_ITEM, SCREEN_STAND_ITEM, LOUNGE_TABLE_ITEM, OVERHEAD_BIN_ITEM
        )),
        new TabSection("floors_walls", List.of(
            CABIN_CARPET_ITEM, AISLE_CARPET_ITEM, CABIN_CURTAIN_ITEM, CABIN_PARTITION_ITEM, CABIN_ARCH_ITEM, CABIN_STAIRS_ITEM, CABIN_LANDING_ITEM,
            CABIN_RAIL_ITEM, SHELF_UNIT_ITEM
        )),
        new TabSection("signs", List.of(
            SEATBELT_SIGN_ITEM, EXIT_SIGN_ITEM, BULKHEAD_SIGN_ITEM, WC_SIGN_ITEM, OVERHEAD_WC_SIGN_ITEM, VACUUM_TOILET_ITEM, LAVATORY_BASIN_ITEM,
            LAV_ICE_ITEM
        )),
        new TabSection("duty_free", List.of(
            DUTY_FREE_COUNTER_ITEM, DUTY_FREE_DISPLAY_ITEM, AWNING_ITEM
        )),
        new TabSection("hold", List.of(
            CARGO_FLOOR_ITEM, CARGO_NET_ITEM, BALL_MAT_ITEM, ULD_CONTAINER_ITEM, SUITCASE_ITEM, GOLDEN_SUITCASE_ITEM, PALLET_RACK_ITEM,
            PARCEL_SCANNER_ITEM
        )),
        new TabSection("garden", List.of(
            PLANTER_ITEM, GARDEN_BED_ITEM, SPRINKLER_ITEM, IRRIGATION_VALVE_ITEM, GROW_LIGHT_ITEM
        )),
        new TabSection("lab", List.of(
            BIOREACTOR_ITEM, HYDROPONIC_RACK_ITEM, ALGAE_COLUMN_ITEM, SAMPLE_CENTRIFUGE_ITEM, LAB_INSTRUMENT_ITEM, LAB_PARTITION_ITEM, LAB_PIPE_ITEM,
            HABITAT_GLASS_ITEM, HABITAT_HATCH_ITEM, HABITAT_FLOOR_ITEM
        )),
        new TabSection("galley", List.of(
            GALLEY_ITEM, GALLEY_OVEN_ITEM, GALLEY_STOWAGE_ITEM, GALLEY_WORKTOP_ITEM, GALLEY_FRIDGE_ITEM, SNACK_MACHINE_ITEM, TROLLEY_ITEM, CHICKEN_MEAL,
            PASTA_MEAL, PRETZELS, ICE_CREAM, LAB_GROWN_STEAK, COFFEE_MACHINE_ITEM, AIRLINE_COFFEE, ESPRESSO, CAPPUCCINO, MOCHA, BABYCINO
        )),
        new TabSection("bar", List.of(
            BAR_COUNTER_ITEM, BACK_BAR_ITEM, BAR_STOOL_ITEM, COCKTAIL_TABLE_ITEM, DRINK_TAP_ITEM, STAR_FIZZ, ROBOT_BARTENDER_ITEM, NEBULA_FIZZ,
            ROCKET_FUEL, ZERO_G_FLOAT, SUPERNOVA_SUNRISE, MOON_MILK
        )),
        new TabSection("gym", List.of(
            BASKETBALL_ITEM, HOOP_ITEM, GLASS_BACKBOARD_ITEM, BALL_RACK_ITEM, SCOREBOARD_ITEM, HIDE_AND_SEEK_BUTTON_ITEM, GYM_FLOOR_ITEM,
            GYM_MAT_ITEM, WALL_BARS_ITEM, CLIMBING_ROPE_ITEM, GYM_RINGS_ITEM, GYM_BENCH_ITEM, SPRINGBOARD_ITEM
        )),
        new TabSection("pool", List.of(
            POOL_MOSAIC_ITEM, POOL_DECK_TILE_ITEM, POOL_COPING_ITEM, POOL_STEPS_ITEM, POOL_LADDER_ITEM, WAVE_MACHINE_ITEM, RUBBER_DUCK_ITEM,
            GIANT_RUBBER_DUCK_ITEM
        )),
        new TabSection("club", List.of(
            TECHNO_DECK_ITEM, SPEAKER_ITEM, DANCE_FLOOR_ITEM, CLUB_WALL_ITEM, NEON_SIGN_ITEM, DISCO_BALL_ITEM, FOG_MACHINE_ITEM, SECRET_HATCH_ITEM
        )),
        new TabSection("den", List.of(
            BALL_PIT_ITEM, BEAN_BAG_ITEM, BUNK_ITEM, BUNK_LADDER_ITEM, SECRET_BOOKSHELF_ITEM, SECRET_PANEL_ITEM, LOOSE_RIVET_ITEM
        )),
        new TabSection("lights", List.of(
            PENDANT_LIGHT_ITEM, HALO_LIGHT_ITEM, LIGHT_CABLE_ITEM, CABIN_LIGHT_ITEM, STARLIGHT_PANEL_ITEM, FAIRY_LIGHTS_ITEM,
            FLOODLIGHT_ITEM, NAV_LIGHT_ITEM, LED_STRIP_ITEM, LED_PANEL_ITEM, LED_CONSOLE_ITEM
        )),
        new TabSection("decorations", List.of(
            MODEL_AIRLINER_ITEM, MODEL_ZEPPELIN_ITEM, MODEL_ROCKET_ITEM, MODEL_FREIGHTER_ITEM, ORRERY_ITEM, BLACK_HOLE_POSTER, SOLAR_SYSTEM_POSTER, QUASAR_POSTER, EARTHRISE_POSTER,
            AIRLINER_PAINTING, ZEPPELIN_PAINTING, ROCKET_PAINTING, FREIGHTER_PAINTING, SHAFT_DECOR_ITEM, GIRDER_DECOR_ITEM, FESTIVE_GARLAND_ITEM, FESTIVE_BOW_ITEM
        )),
        new TabSection("control_tower", List.of(
            TOWER_RADIO_ITEM, TOWER_RADAR_ITEM, TRANSPONDER_ITEM, FLIGHT_STRIP_BOARD_ITEM, ATIS_SCREEN_ITEM, WIND_SOCK_ITEM, MOTION_SENSOR_ITEM,
            LIFT_PANEL_ITEM
        )),
        new TabSection("terminal", List.of(
            CHECK_IN_DESK_ITEM, BOARDING_PASS, JET_BRIDGE_ITEM
        ))
    );

    private static final Set<Supplier<? extends Item>> FULL_ZEPPELIN_BLUEPRINTS =
        Set.of(ZEPPELIN_BLUEPRINT, FURNISHED_ZEPPELIN_BLUEPRINT, FESTIVE_ZEPPELIN_BLUEPRINT);

    private static boolean inTab(Supplier<? extends Item> item) {
        return ZeppelinSize.fullAllowed() || !FULL_ZEPPELIN_BLUEPRINTS.contains(item);
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("skyliners", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.skyliners"))
        .icon(() -> AIRLINER_BLUEPRINT.get().getDefaultInstance())
        .displayItems((parameters, output) -> TAB_SECTIONS.forEach(section -> section.items().stream().filter(SkylinersRegistry::inTab)
            .forEach(item -> output.accept(item.get()))))
        .build());

    private SkylinersRegistry() {
    }

    private static BlockBehaviour.Properties spaceRock(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE).noLootTable().lightLevel(state -> light);
    }

    private static BlockBehaviour.Properties metal(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(2.0F, 6.0F).sound(SoundType.COPPER).isValidSpawn(SkylinersRegistry::never);
    }

    private static DeferredBlock<ConsoleBlock> consoleModule(String name, ConsoleKind kind) {
        return BLOCKS.registerBlock(name, properties -> new ConsoleBlock(properties, kind),
            metal(MapColor.COLOR_GRAY).noOcclusion().dynamicShape().lightLevel(state -> CONSOLE_GLOW));
    }

    private static FoodProperties.Builder sip() {
        return new FoodProperties.Builder().nutrition(MOCKTAIL_NUTRITION).saturationModifier(MOCKTAIL_SATURATION).alwaysEdible();
    }

    private static Item.Properties mocktail(FoodProperties.Builder food) {
        return new Item.Properties().stacksTo(MOCKTAILS_STACK).food(food.build());
    }

    private static BlockBehaviour.Properties luggage(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(0.8F).sound(SoundType.WOOL).noOcclusion()
            .pushReaction(PushReaction.DESTROY).isValidSpawn(SkylinersRegistry::never);
    }

    private static BlockBehaviour.Properties poolTile(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5F, 6.0F).sound(SoundType.STONE).isValidSpawn(SkylinersRegistry::never);
    }

    private static BlockBehaviour.Properties gymFitting(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.0F).noOcclusion().pushReaction(PushReaction.DESTROY)
            .isValidSpawn(SkylinersRegistry::never);
    }

    private static boolean never(BlockState state, BlockGetter level, BlockPos pos, EntityType<?> type) {
        return false;
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, name)));
    }

    private static BlockBehaviour.Properties carpet() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.1F).sound(SoundType.WOOL).ignitedByLava()
            .isValidSpawn(SkylinersRegistry::never);
    }

    private static BlockBehaviour.Properties fabric() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.8F, 6.0F).sound(SoundType.WOOL).isValidSpawn(SkylinersRegistry::never);
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.of()
            .strength(1.0F, 6.0F)
            .sound(SoundType.GLASS)
            .noOcclusion()
            .isValidSpawn(SkylinersRegistry::never)
            .isRedstoneConductor((state, level, pos) -> false)
            .isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false);
    }

    static void register(IEventBus modEventBus) {
        for (String old : new String[]{"windscreen", "cockpit_windscreen"}) {
            BLOCKS.addAlias(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, old), COCKPIT_GLASS.getId());
        }
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "wall_light"), HALO_LIGHT_ITEM.getId());
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "light_strip"), LED_STRIP_ITEM.getId());
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        TABS.register(modEventBus);
        SOUNDS.register(modEventBus);
        PARTICLES.register(modEventBus);
        DATA_COMPONENTS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        ATTACHMENT_TYPES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
    }
}
