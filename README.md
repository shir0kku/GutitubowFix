# GutitubowFix

このプラグインはGutitubowプラグインのバグフィックス版であり、新機能はありません。

元リポジトリ: https://github.com/AZerl0/Gutitubow

## 主な修正内容

- **オフハンドに矢を持つと無限に弓矢を撃てるバグ修正**（`ItemListener` で F キー／ホットバー入れ替えによる移動禁止アイテムのオフハンド移動をブロックし、`GamePlayer.getArrowItemSlot()` でもオフハンド(40)を消費対象に含める）
- **2 試合目以降の透明化（スキン消失）バグ修正**（`EntityFlagManager` の `0x32` → `0x20` / `0x128` → `0x80` ビット誤指定修正、差分フラグ管理化、`GameImpl.reset()` でのフラグ・透明化クリア）
- **名前リセット時のタイポ修正**（`Profile.resetName()` の `skins.remove` → `names.remove` および優先度参照修正）
- **フェーズ生存回復の体力上限オーバー例外防止**（`Attribute.MAX_HEALTH` でクランプ）
- **優勝決定の最終キルがランキングに反映されないバグ修正**（`onKill()` の加算後に `checkGameOver()` を実行）
- **DUO / TRIO 終了時の他チーム表示色修正**
- **発光カラー設定時のチーム名重複例外防止**（`EntityGlowManager.setGlowColor()`）
- **`deathOrder` 重複処理・`TeamManager.randomTeam()` の観戦者除外・`resetTotalKill()` 追加**

## 動作環境

- Paper 26.3（Java 25）
- 必須依存プラグイン: `PacketEvents`, `NBTAPI`
