package dev.noclip.backrooms;

import dev.noclip.backrooms.monsters.antcolony.AntColonyRenderer;
import dev.noclip.backrooms.core.economy.WalletClient;
import dev.noclip.backrooms.core.floors.FloorsClient;
import dev.noclip.backrooms.core.trade.ShopClient;
import dev.noclip.backrooms.core.look.Look;
import dev.noclip.backrooms.core.look.ItemTooltips;
import dev.noclip.backrooms.core.people.People;
import dev.noclip.backrooms.core.people.PersonModel;
import dev.noclip.backrooms.core.people.PersonRenderer;
import dev.noclip.backrooms.core.rpg.RpgClient;
import dev.noclip.backrooms.core.trip.PullClient;
import dev.noclip.backrooms.crafting.BackroomsCrafting;
import dev.noclip.backrooms.crafting.BackroomsStationScreen;
import dev.noclip.backrooms.crafting.StationType;
import dev.noclip.backrooms.items.armor.BackroomsArmorRenderer;
import dev.noclip.backrooms.props.BackroomsProps;
import dev.noclip.backrooms.props.BlenderPropRenderer;
import dev.noclip.backrooms.weapons.WeaponAnimState;
import dev.noclip.backrooms.weapons.WeaponCrosshairHud;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import dev.noclip.backrooms.level0p1.robots.Robot;
import dev.noclip.backrooms.level0p1.robots.RobotModel;
import dev.noclip.backrooms.level0p1.robots.RobotRenderer;
import dev.noclip.backrooms.level0p1.robots.Robots;
import dev.noclip.backrooms.monsters.Monsters;
import dev.noclip.backrooms.monsters.arms.ArmsModel;
import dev.noclip.backrooms.monsters.arms.ArmsRenderer;
import dev.noclip.backrooms.monsters.bacteria.BacteriaModel;
import dev.noclip.backrooms.monsters.bacteria.BacteriaRenderer;
import dev.noclip.backrooms.monsters.beastlevel5.BeastOfLevel5Model;
import dev.noclip.backrooms.monsters.beastlevel5.BeastOfLevel5Renderer;
import dev.noclip.backrooms.monsters.bonethief.BoneThiefModel;
import dev.noclip.backrooms.monsters.bonethief.BoneThiefRenderer;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalCuisineModel;
import dev.noclip.backrooms.monsters.cannibalcuisine.CannibalCuisineRenderer;
import dev.noclip.backrooms.monsters.clump.ClumpModel;
import dev.noclip.backrooms.monsters.clump.ClumpRenderer;
import dev.noclip.backrooms.monsters.crawler.CrawlerModel;
import dev.noclip.backrooms.monsters.crawler.CrawlerRenderer;
import dev.noclip.backrooms.monsters.deathmoth.DeathmothModel;
import dev.noclip.backrooms.monsters.deathmoth.DeathmothRenderer;
import dev.noclip.backrooms.monsters.deathrat.DeathRatModel;
import dev.noclip.backrooms.monsters.deathrat.DeathRatRenderer;
import dev.noclip.backrooms.monsters.duller.DullerModel;
import dev.noclip.backrooms.monsters.duller.DullerRenderer;
import dev.noclip.backrooms.monsters.faceling.FacelingModel;
import dev.noclip.backrooms.monsters.faceling.FacelingRenderer;
import dev.noclip.backrooms.monsters.hound.HoundModel;
import dev.noclip.backrooms.monsters.hound.HoundRenderer;
import dev.noclip.backrooms.monsters.BoxRig;
import dev.noclip.backrooms.monsters.mothbrood.MothBroodModel;
import dev.noclip.backrooms.monsters.mothbrood.MothBroodRenderer;
import dev.noclip.backrooms.monsters.jerry.JerryModel;
import dev.noclip.backrooms.monsters.jerry.JerryRenderer;
import dev.noclip.backrooms.monsters.nguithrxurh.NguithrxurhModel;
import dev.noclip.backrooms.monsters.nguithrxurh.NguithrxurhRenderer;
import dev.noclip.backrooms.monsters.partygoer.PartygoerModel;
import dev.noclip.backrooms.monsters.partygoer.PartygoerRenderer;
import dev.noclip.backrooms.monsters.partypooper.PartypooperModel;
import dev.noclip.backrooms.monsters.partypooper.PartypooperRenderer;
import dev.noclip.backrooms.monsters.photoshop.PhotoshopModel;
import dev.noclip.backrooms.monsters.photoshop.PhotoshopRenderer;
import dev.noclip.backrooms.monsters.samantha.SamanthaModel;
import dev.noclip.backrooms.monsters.samantha.SamanthaRenderer;
import dev.noclip.backrooms.monsters.shadowsecretary.ShadowSecretaryRenderer;
import dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnakeModel;
import dev.noclip.backrooms.monsters.shepherdsnake.ShepherdSnakeRenderer;
import dev.noclip.backrooms.monsters.thingoflevel7.ThingOfLevel7Renderer;
import dev.noclip.backrooms.monsters.tiny.TinyModel;
import dev.noclip.backrooms.monsters.tiny.TinyRenderer;
import dev.noclip.backrooms.monsters.shriek.ShriekModel;
import dev.noclip.backrooms.monsters.shriek.ShriekRenderer;
import dev.noclip.backrooms.monsters.skinstealer.SkinStealerModel;
import dev.noclip.backrooms.monsters.skinstealer.SkinStealerRenderer;
import dev.noclip.backrooms.monsters.smiler.SmilerModel;
import dev.noclip.backrooms.monsters.smiler.SmilerRenderer;
import dev.noclip.backrooms.monsters.windowentity.WindowEntityModel;
import dev.noclip.backrooms.monsters.windowentity.WindowEntityRenderer;
import dev.noclip.backrooms.monsters.wretch.WretchModel;
import dev.noclip.backrooms.monsters.wretch.WretchRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

/**
 * Client-only setup: how monsters look. Code here lives in src/client and only runs in the game client,
 * never on a dedicated server.
 */
public final class BackroomsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		dev.noclip.backrooms.core.look.MeshItemRenderer.register();
		Look.register();
		dev.noclip.backrooms.core.gravity.GravityClient.register();
		dev.noclip.backrooms.core.pack.LevelPacks.allTextureFolders()
				.forEach(dev.noclip.backrooms.core.look.LevelAtlas::registerFolder);
		dev.noclip.backrooms.core.look.LevelAtlasClient.register();
		for (var packClient : net.fabricmc.loader.api.FabricLoader.getInstance()
				.getEntrypoints(dev.noclip.backrooms.core.pack.LevelPacks.CLIENT_ENTRYPOINT,
						dev.noclip.backrooms.core.pack.LevelPackClient.class)) {
			packClient.registerClient();
		}
		ItemTooltips.register();
		dev.noclip.backrooms.level0.film.FilmLook.register();
		dev.noclip.backrooms.level0.Level0Ghosts.register();
		dev.noclip.backrooms.level0.NoclipFallClient.register();
		dev.noclip.backrooms.level0.EdgeStatic.register();
		dev.noclip.backrooms.level4.Level4Client.register();
		dev.noclip.backrooms.level5.Level5Client.register();
		dev.noclip.backrooms.level6.Level6Client.register();
		dev.noclip.backrooms.level7.Level7Client.register();
		dev.noclip.backrooms.level8.Level8Client.register();
		dev.noclip.backrooms.level9.Level9Client.register();
		dev.noclip.backrooms.skybreak.SkybreakClient.register();
		FloorsClient.register();
		ShopClient.register();
		dev.noclip.backrooms.core.org.OrgClient.register();
		WalletClient.register();
		dev.noclip.backrooms.core.locker.SafeboxClient.register();
		RpgClient.register();
		PullClient.register();
		dev.noclip.backrooms.core.quota.QuotaClient.register();
		dev.noclip.backrooms.core.trip.MissionReportScreen.register();
		dev.noclip.backrooms.core.field.PhotoClient.register();
		dev.noclip.backrooms.headquarters.DepartureScreen.register();
		dev.noclip.backrooms.core.trip.AnomalyClient.register();
		dev.noclip.backrooms.core.locker.ResearchClient.register();
		for (StationType station : StationType.values()) {
			MenuScreens.register(BackroomsCrafting.menuType(station), BackroomsStationScreen::new);
		}
		BlockEntityRenderers.register(BackroomsProps.PROP_BLOCK_ENTITY, BlenderPropRenderer::new);
		BlockEntityRenderers.register(dev.noclip.backrooms.headquarters.CodexBlocks.FRAME_ENTITY, dev.noclip.backrooms.headquarters.CodexFrameRenderer::new);
		BlockEntityRenderers.register(dev.noclip.backrooms.level1.Level1Blocks.VEHICLE_BLOCK_ENTITY,
				dev.noclip.backrooms.level1.Level1VehicleRenderer::new);
		BackroomsArmorRenderer.registerAll();
		WeaponAnimState.register();
		WeaponCrosshairHud.register();
		ModelLayerRegistry.registerModelLayer(HoundModel.LAYER, HoundModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.HOUND, HoundRenderer::new);
		ModelLayerRegistry.registerModelLayer(SmilerModel.LAYER, SmilerModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.SMILER, SmilerRenderer::new);
		ModelLayerRegistry.registerModelLayer(SkinStealerModel.LAYER, SkinStealerModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.SKIN_STEALER, SkinStealerRenderer::new);
		ModelLayerRegistry.registerModelLayer(ClumpModel.LAYER, ClumpModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.CLUMP, ClumpRenderer::new);
		ModelLayerRegistry.registerModelLayer(DullerModel.LAYER, DullerModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.DULLER, DullerRenderer::new);
		ModelLayerRegistry.registerModelLayer(ArmsModel.LAYER, ArmsModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.ARMS, ArmsRenderer::new);
		ModelLayerRegistry.registerModelLayer(WretchModel.LAYER, WretchModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.WRETCH, WretchRenderer::new);
		ModelLayerRegistry.registerModelLayer(ShriekModel.LAYER, ShriekModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.SHRIEK, ShriekRenderer::new);
		ModelLayerRegistry.registerModelLayer(CrawlerModel.LAYER, CrawlerModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.CRAWLER, CrawlerRenderer::new);
		ModelLayerRegistry.registerModelLayer(ShepherdSnakeModel.LAYER, ShepherdSnakeModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.SHEPHERD_SNAKE, ShepherdSnakeRenderer::new);
		EntityRendererRegistry.register(Monsters.THING_OF_LEVEL7, ThingOfLevel7Renderer::new);
		ModelLayerRegistry.registerModelLayer(TinyModel.LAYER, TinyModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.TINY, TinyRenderer::new);
		ModelLayerRegistry.registerModelLayer(NguithrxurhModel.LAYER, NguithrxurhModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.NGUITHRXURH, NguithrxurhRenderer::new);
		ModelLayerRegistry.registerModelLayer(DeathmothModel.LAYER, DeathmothModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.DEATHMOTH, DeathmothRenderer::new);
		ModelLayerRegistry.registerModelLayer(FacelingModel.LAYER, FacelingModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.FACELING, FacelingRenderer::new);
		ModelLayerRegistry.registerModelLayer(PartygoerModel.LAYER, PartygoerModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.PARTYGOER, PartygoerRenderer::new);
		ModelLayerRegistry.registerModelLayer(BacteriaModel.LAYER, BacteriaModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.BACTERIA, BacteriaRenderer::new);
		ModelLayerRegistry.registerModelLayer(BoneThiefModel.LAYER, BoneThiefModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.BONE_THIEF, BoneThiefRenderer::new);
		ModelLayerRegistry.registerModelLayer(PartypooperModel.LAYER, PartypooperModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.PARTYPOOPER, PartypooperRenderer::new);
		ModelLayerRegistry.registerModelLayer(BeastOfLevel5Model.LAYER, BeastOfLevel5Model.RIG::layer);
		EntityRendererRegistry.register(Monsters.BEAST_LEVEL5, BeastOfLevel5Renderer::new);
		ModelLayerRegistry.registerModelLayer(WindowEntityModel.LAYER, WindowEntityModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.WINDOW_ENTITY, WindowEntityRenderer::new);
		ModelLayerRegistry.registerModelLayer(JerryModel.LAYER, JerryModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.JERRY, JerryRenderer::new);
		BoxRig antRig = BoxRig.load("ant_colony");
		ModelLayerRegistry.registerModelLayer(AntColonyRenderer.LAYER, antRig::layer);
		EntityRendererRegistry.register(Monsters.ANT_COLONY, context -> new AntColonyRenderer(context, antRig));
		BoxRig larvaRig = BoxRig.load("moth_larva");
		ModelLayerRegistry.registerModelLayer(MothBroodModel.layer("moth_larva"), larvaRig::layer);
		EntityRendererRegistry.register(Monsters.MOTH_LARVA,
				context -> new MothBroodRenderer(context, "moth_larva", larvaRig, 0.3F));
		BoxRig praetorRig = BoxRig.load("praetor_moth");
		ModelLayerRegistry.registerModelLayer(MothBroodModel.layer("praetor_moth"), praetorRig::layer);
		EntityRendererRegistry.register(Monsters.PRAETOR_MOTH,
				context -> new MothBroodRenderer(context, "praetor_moth", praetorRig, 0.5F));
		BoxRig queenRig = BoxRig.load("moth_queen");
		ModelLayerRegistry.registerModelLayer(MothBroodModel.layer("moth_queen"), queenRig::layer);
		EntityRendererRegistry.register(Monsters.MOTH_QUEEN,
				context -> new MothBroodRenderer(context, "moth_queen", queenRig, 1.0F));
		ModelLayerRegistry.registerModelLayer(DeathRatModel.LAYER, DeathRatModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.DEATH_RAT, DeathRatRenderer::new);
		ModelLayerRegistry.registerModelLayer(CannibalCuisineModel.LAYER, CannibalCuisineModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.CANNIBAL_CUISINE, CannibalCuisineRenderer::new);
		ModelLayerRegistry.registerModelLayer(PhotoshopModel.LAYER, PhotoshopModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.PHOTOSHOP, PhotoshopRenderer::new);
		ModelLayerRegistry.registerModelLayer(SamanthaModel.LAYER, SamanthaModel.RIG::layer);
		EntityRendererRegistry.register(Monsters.SAMANTHA, SamanthaRenderer::new);
		EntityRendererRegistry.register(Monsters.SHADOW_SECRETARY, ShadowSecretaryRenderer::new);
		ModelLayerRegistry.registerModelLayer(RobotModel.LAYER, RobotModel.RIG::layer);
		for (Robot.Kind kind : Robot.Kind.values()) EntityRendererRegistry.register(Robots.type(kind), context -> new RobotRenderer(context, kind));
		ModelLayerRegistry.registerModelLayer(PersonModel.LAYER, PersonModel.RIG::layer);
		for (String look : People.LOOKS) EntityRendererRegistry.register(People.type(look), context -> new PersonRenderer(context, look));
	}
}
