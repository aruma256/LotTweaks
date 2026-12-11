# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

LotTweaks is a Minecraft mod that adds productivity tweaks for builders in Creative mode. Client と server の両方に入る mod で、Palette / Smart Pick は client のみ、Replace Block / Reach Extension は server 側にも必要。

リポジトリは共通層と loader 層に分かれている（構成は姉妹 mod の PocketPalette `../pocketpalette` と揃えてある）:
- `common/` - 共通層。単体の Gradle プロジェクトではなく、loader の `build.gradle` が `srcDir` で参照してコンパイルする
- `fabric/` - Fabric 層 (Minecraft 26.4) **← 現状唯一の loader**

過去には `forge/` サブディレクトリで Forge 版（Minecraft 1.21、mod version 2.2.5）も保守していたが、メンテナンス停止に伴い削除済み（履歴は git log を参照）。NeoForge 等へ移植する場合は `neoforge/` を兄弟ディレクトリとして追加し、`common/` を同じ要領で取り込む（PocketPalette の `neoforge/` が参考になる）。

## 層の分け方

- **依存は loader 層 → 共通層の一方向**。`common/` からは Minecraft（vanilla）の API と Brigadier などだけを使い、loader の API（Fabric API、`@Environment` など）や loader 層のクラスを参照しない。
- **loader 層の仕事は変換だけ**。loader のイベントやフックを受けて `LotTweaksClient`（client）や `ModNetwork` / `AdjustRangeHelper`（server）を呼ぶ。loader ごとの差は loader 層で吸収し、必要な値（hovered slot、描画用の `PoseStack` など）は引数で渡す。
- **loader 層のクラスは `...lottweaks.fabric` パッケージに置く**。それ以外のパッケージは `common/` だけが持つ。
- 例外は 1 つだけ: vanilla の pick block（`Minecraft.pickBlockOrEntity`、private）を呼ぶ手段を、loader 層が `LotTweaksClient.setVanillaPickInvoker` で渡す。
- パケットの送信は vanilla の `ServerboundCustomPayloadPacket` / `ClientboundCustomPayloadPacket` で行うので共通層にある。payload type の登録と受信の振り分けは loader 層。

## Development Environment

This is a Windows native environment. Run Git and Gradle directly:
```cmd
cd fabric
.\gradlew build
git status
```

## Build Commands

```bash
cd fabric
./gradlew build      # Full build (includes unit tests)
./gradlew test       # Run unit tests
./gradlew jar        # Build JAR only
./gradlew runClient  # Launch dev client
./gradlew runClientGameTest  # 実クライアントを起動して通しで検証する
```

Fabric uses Java 25（Minecraft 26.1 以降の要件）。26.1 以降は難読化が廃止されており、mappings は不要。

mod のバージョンは `fabric/gradle.properties` の `mod_version` だけで管理する。server が client に伝えるバージョン（handshake）も `fabric.mod.json` 経由でここから取るので、ソース中にバージョン定数は無い。

## Testing

- **Unit test**（`common/src/test/`、JUnit Jupiter）: `MinecraftBootstrapExtension` で registry を初期化して実行する。クライアント本体（`Minecraft.getInstance()`）は無いので、enchantment など world の registry が要る components は解決できない。
- **Client game test**（`fabric/src/gametest/` の `LotTweaksClientGameTest`、`./gradlew runClientGameTest`）: 実クライアントでシングルプレイのワールドを作り、キー入力・mixin・client-server パケットを通しで検証する（handshake、同梱 default config の読み込み、Palette、Replace Block、Smart Pick、Reach Extension、Palette Editor）。別 mod（`lottweaks-test`）として読み込む。実行中は Minecraft のウィンドウが開く。挙動を変えたらここも更新する。

CI（`.github/workflows/ci.yml`、GitHub Actions、Ubuntu 24.04、Java 25）は `build` と `runClientGameTest` を実行する。

## Architecture

### 共通層（`common/`）

`src/main/`（両サイド）、`src/client/`（client のみ。Minecraft のクライアントクラスを使う）、`src/test/` を持つ。Fabric の split environment に合わせた分け方で、NeoForge のように split しない loader では `main` と `client` を同じ source set に入れればよい。

`src/main/` — `com.github.aruma256.lottweaks`:
- `LotTweaks.java` - MODID / LOGGER / `CONFIG`（設定値。現状はハードコード）
- `AdjustRangeHelper.java` - Reach Extension の server 側。`BLOCK_INTERACTION_RANGE` の modifier を管理し、Creative でなくなったら外す
- `network/ModNetwork.java` - payload（ReplaceBlock / ReachExtension / Handshake）の定義と server 側の処理。**wire format は旧バージョンと互換を保つ**

`src/client/` — `com.github.aruma256.lottweaks.client`:
- `LotTweaksClient.java` - loader 層からの入口。キー、tick、スクロール、HUD 描画、ブロック outline、コンテナ画面の入力、接続・handshake、config 読み込みを受ける
- `LotTweaksCommand.java` - `/lottweaks add [1|2]`、`/lottweaks reload`。loader ごとに異なる command source に合わせて generic
- `ModNetworkClient.java` - client → server の payload 送信
- `keybinding/` - `KeyBase`（press / release / double-tap 検出）、`ItemCycleKeyBase`（Creative でスクロールして手持ちを差し替える共通部）、`PaletteKey`（R）、`SmartPickKey`（V）+ `BlockSearcher` / `PickHistory`、`ReplaceBlockKey`（G）、`ReachExtensionKey`（U）
- `palette/` - Item group cycling system（PocketPalette と共通の実装）:
  - `ItemPalette.java` - 2-stage lookup（exact component match → base item への fallback）
  - `ItemState.java` - Component-aware ItemStack wrapper (HashMap key compatible)
  - `ItemGroupsConfigLoader.java` - JSON config read/write（`config/LotTweaks-ItemGroups.json`、保存は一時ファイル経由の atomic move）
  - `PaletteConfigManager.java` - Config lifecycle（legacy migration → default のコピー → load、編集可否の管理）
  - `PaletteEditModel.java` - Palette Editor の GUI 非依存な編集セッション
  - `ConfigMigrator.java` - Legacy text format（`LotTweaks-BlockGroups.txt` / `LotTweaks-BlockGroups2.txt`）→ JSON migration。**LotTweaks 固有**
  - `ItemValidation.java` - Item/stack validity checks
- `gui/` - Palette Editor。`PaletteEditorOpener`（コンテナ画面でアイテムに hover して Palette キー → 開く。Creative のみ）、`PaletteEditScreen`
- `render/` - `ItemStackRenderer`（候補の円形 / 直線表示）、`HudTextRenderer`、`SelectionBoxRenderer`

Resources: `src/client/resources/assets/lottweaks/`（`default-item-groups.json`、`lang/`）、`src/main/resources/assets/lottweaks/icon.png`。

### Key Design Decisions
- **Config に warning があっても読める分は使う。ただし編集は止める**: 無効な ID や重複は項目単位の warning にして残りを読み込む（MC の更新でアイテムが消えても Palette 全体は止めない）。warning が 1 件でもあると Palette Editor と `/lottweaks add` は無効になる。保存すると読めなかった項目がファイルから消えるため。PocketPalette は warning があると何も読み込まないので、ここは意図的に違う。
- **同梱 default config は warning 0 で読めること**: そうでないと新規ユーザーが最初から編集できない。default には enchantment 付きの弓があり world の registry が要るので、unit test（`DefaultItemGroupsTest`）は ID のみ、client game test が実際の読み込みを検証する。
- **Palette Editor は base item（components なし）を追加する**。components 付きで登録するには `/lottweaks add`（ホットバーの並びをそのまま 1 サイクルとして登録）か JSON の手編集。
- **Palette のキー名 `key.lottweaks.palette` は変えない**: PocketPalette がこの名前で LotTweaks の Palette キーを探し、Creative で同じキーなら LotTweaks に譲る。逆に LotTweaks の Editor は Creative でしか開かないので、Survival では PocketPalette 側が開く。
- **Text input takes priority over the editor key**: Editor は `AbstractContainerScreen.keyPressed` まで未処理で届いたキーでだけ開く（Creative の検索欄に入力中は開かない）。Fabric は `ContainerKeyHook` でその地点を hook し、`isInputCaptured()` の間は開かない（26.4 以降、検索欄に入力中も `super.keyPressed` まで届くため）。
- **Scroll の向き**: Palette キーを押しながら上スクロールで config の並びを逆順に進む（従来の LotTweaks の挙動。PocketPalette とは逆）。

### Fabric 層（`fabric/`）

- **Source structure**: split environment。`common/src/main` を `main`、`common/src/client` を `client` source set に `srcDir` で取り込む。`src/main/` は `fabric/LotTweaksFabric`（`ModInitializer`）と `fabric.mod.json`、`src/client/` は `fabric/LotTweaksFabricClient`（`ClientModInitializer`）と mixin。
- **Mixin**（`fabric/mixin/`、client のみ）:
  - `MouseScrollRedirector` - スクロール横取り
  - `HotbarRendererHook` - HUD 描画のフック（候補リング、メッセージ。Replace Block の実行もここで駆動）
  - `VanillaPickInvoker` - `Minecraft.pickBlockOrEntity` の invoker
  - `AbstractContainerScreenAccessor` - Editor 起動用に `getHoveredSlot()`（26.4 以降は `SlotWidget` を返す）を公開。`Slot` への変換は `LotTweaksFabricClient.getHoveredSlot`
  - `ContainerKeyHook` - `AbstractContainerScreen.keyPressed` 内の `super.keyPressed`（2 箇所）を包み、未処理のキーで Editor を開く
- **Fabric API**: `ClientTickEvents`、`KeyMappingHelper`、`ClientPlayConnectionEvents`、`ClientPlayNetworking` / `ServerPlayNetworking` / `PayloadTypeRegistry`、`ClientCommandRegistrationCallback`、`ScreenEvents` / `ScreenMouseEvents`、`LevelRenderEvents.BEFORE_BLOCK_OUTLINE`、`AttackBlockCallback`、`ServerTickEvents`、`ServerPlayConnectionEvents`。

## PocketPalette との関係

`../pocketpalette` は Palette 機能を Survival 向けに切り出した client-only の姉妹 mod。`palette/`（`ConfigMigrator` を除く）、`gui/`、`keybinding/KeyBase` とそのテストはほぼ同じコードなので、片方を直したらもう片方にも当てる。意図的な差分:
- `PaletteConfigManager`: legacy migration、warning があっても読み込む、`addCycleAndSave`
- `ItemPalette`: `containsExactItem`（`/lottweaks add` の重複チェック用）
- `PaletteEditorOpener`: Creative でのみ開く
- LotTweaks に無いもの: `InventorySwapper` / `PaletteSession`（Survival の所持品スワップ）、`DefaultItemGroupsCatalog`（default config の生成。LotTweaks の default は手書きの JSON）
