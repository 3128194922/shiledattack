# Shield Auto Attack

一个 Minecraft Forge 模组，提供盾牌自动收放、长按自动攻击、盾牌瞬时格挡、盾反、双手武器限制、穿草攻击、弓蓄力进度条与攻击不打断疾跑/游泳功能。本mod由AI编写。

## 参考MOD
- [responsive-shields](https://github.com/Revvilo/responsive-shields/tree/1.18.x-1.20.4?tab=License-1-ov-file)：盾牌举起延迟 Mixin 实现参考
- [combat-nouveau](https://github.com/fuzs/combat-nouveau)：长按攻击机制参考，攻击不打断疾跑参考。
- [CerebroCanibalus/cortes-combat at port/1.20.1](https://github.com/CerebroCanibalus/cortes-combat/tree/port/1.20.1?tab=GPL-3.0-1-ov-file)：蓄力机制和锥型范围参考
- https://github.com/ZsoltMolnarrr/BetterCombat/tree/1.20.1：双手武器实现参考
- https://github.com/BunnyCinnamon/OffHandCombat：双持武器实现参考
- [Exoneration/CleanCut: Fight enemies back through grass and other similar obstructions!](https://github.com/Exoneration/CleanCut)：穿草攻击

## 环境要求

| 项目 | 版本 |
|------|------|
| Minecraft | 1.20.1 |
| Forge | 47.4.6+ |
| Java | 17 |
| KubeJS（可选） | 2001.6.5+，用于盾反回传事件 `ParryEvents.parried` |

## 功能介绍

### 1. 盾牌自动收放

当玩家举盾状态下按下攻击键时，模组会自动：

1. 瞬间放下盾牌（`stopUsingItem`）
2. 执行攻击
3. 在同一 tick 结束时，如果右键仍在按下状态，自动重新举起盾牌

整个过程对玩家而言是无缝的，实现「举盾同时攻击」的体验。盾牌识别使用 `forge:tools/shields` 物品标签，自动检测主手/副手的盾牌位置。

### 2. 长按自动攻击

模仿自 [combat-nouveau](https://github.com/fuzs/combat-nouveau) 的长按攻击机制。按住攻击键时，当武器攻击冷却恢复满（`getAttackStrengthScale >= 1.0`）且准星对准实体时，自动发起攻击。

**攻击间隔完全由武器本身的攻击速度（Attack Speed）属性决定**，无需手动配置：

| 武器类型 | 攻击速度 | 约每 N ticks 攻击一次 |
|---------|---------|---------------------|
| 剑 | 1.6 | ~12.5 ticks |
| 斧 | 1.0 | ~20 ticks |
| 镐 | 1.0 | ~20 ticks |
| 锹 | 1.0 | ~20 ticks |

> 仅在准星对准实体时触发，不影响方块挖掘。

### 3. 自动挥动武器（Auto Swing Tag）

通过物品标签 `shiledattack:auto_swing` 标记的武器，在长按攻击键时，攻击冷却恢复满后**立即挥动**，无需准星对准实体。

- 默认 tag 为空，玩家/整合包作者可自行添加武器
- 适用于挥动本身具有特殊效果的模组武器（如挥动触发技能、发射投射物等）

**兼容机制：**

| 场景 | 行为 |
|------|------|
| 准星对准实体 | 正常攻击（触发 `hurtEnemy`） |
| 空挥（无实体） | 触发 `PlayerInteractEvent.LeftClickEmpty` 事件 |

空挥时通过 Forge 事件总线发送 `LeftClickEmpty` 事件，兼容 Cataclysm 的 `ILeftClick` 接口机制：
1. 客户端触发 `LeftClickEmpty` → Cataclysm 检测 `ILeftClick` 物品 → 发送 `MessageSwingArm` 包
2. 服务端调用 `onLeftClick` → `launchTornado` → 生成 `Sandstorm_Projectile` 旋风

Tag 文件位置：`data/shiledattack/tags/items/auto_swing.json`

添加武器示例：

```json
{
  "replace": false,
  "values": [
    "cataclysm:ancient_spear",
    "minecraft:diamond_sword",
    "mymod:skill_sword"
  ]
}
```

> 注：`cataclysm:ancient_spear` 加入 tag 后，长按即可自动空挥召唤旋风。

也可通过 KubeJS、CraftTweaker 等工具动态添加。

### 4. 潜行自动举盾

玩家潜行时自动举起盾牌（副手优先，其次主手）。右键按下时自动放下盾牌释放主手右键事件，右键松开时自动重新举盾，实现无缝切换。

**核心机制（边沿触发 + keyUse 状态模拟）：**

| 场景 | 行为 |
|------|------|
| 潜行且未按右键 | `raiseShield()` 发包举盾 → `keyUse.setDown(true)` 防止原版释放 |
| 潜行中右键按下瞬间 | `stopUsingItem()` 放盾 → 原版 `handleKeybinds` 处理主手右键 |
| 潜行中右键持续按住 | 不干预，让原版处理主手物品或副手盾牌 |
| 潜行中右键松开 | `raiseShield()` 重新举盾 → `keyUse.setDown(true)` |
| 潜行中攻击 | 放盾攻击 → `Phase.END` 重新举盾 |
| 停止潜行 | `stopUsingItem()` 放下自动举起的盾牌 |

**技术要点：**
- **`gameMode.releaseUsingItem()` 而非 `stopUsingItem()`**：`stopUsingItem()` 是纯本地操作，不通知服务端，会导致服务端仍认为玩家在举盾，主手物品（如弓）的右键事件被服务端忽略。`releaseUsingItem()` 发送 `ServerboundPlayerActionPacket[RELEASE_USE_ITEM]` 数据包，确保服务端同步释放盾牌状态
- **`keyUse.setDown(true)` 防释放**：原版 `handleKeybinds()` 在 `isUsingItem()=true` 且 `keyUse.isDown()=false` 时会调用 `releaseUsingItem()` 释放盾牌。在 `Phase.START` 设置 `keyUse.setDown(true)` 阻止释放，在 `Phase.END` 恢复 `keyUse.setDown(false)`
- **`Phase.START` 在 `handleKeybinds()` 之前**：可在原版处理前调整状态
- **右键按下瞬间放盾**：仅在 `!wasRealKeyUseDown` 边沿触发，避免持续按住时反复放盾举盾
- **`gameMode.useItem()` 发包**：确保服务端同步举盾状态，减伤判定生效

### 5. 盾牌瞬时格挡（Mixin 取消举起延迟）

原版 Minecraft 在 `LivingEntity.isBlocking()` 中硬编码了 5 tick 的盾牌举起延迟：右键举起盾牌后，必须经过 5 tick 才能真正格挡攻击。本模组通过 Mixin `@ModifyConstant` 将该硬编码常量替换为可配置值，默认设为 0，实现盾牌举起后**立即格挡**。

**原版判定逻辑：**

```java
// LivingEntity.isBlocking()
return item.getUseDuration(this.useItem) - this.useItemRemaining >= 5;
```

**Mixin 替换：**

```java
@Mixin(LivingEntity.class)
public class MixinTicksConst {
    @ModifyConstant(method = "isBlocking", constant = @Constant(intValue = 5))
    private int shiledattack$setShieldUseDelay(int constant) {
        if (Config.shieldDelayOverride) {
            return Config.shieldRaiseDelay;
        }
        return constant;
    }
}
```

**延迟取值参考：**

| `shieldRaiseDelay` | 效果 |
|--------------------|------|
| 0（默认） | 瞬间格挡，右键即生效，适合高节奏战斗 |
| 1-2 | 兼顾手感与平衡，保留少量反应窗口 |
| 5 | 等同原版 |

> 服务端侧生效：`isBlocking()` 在 `LivingEntity.hurt()` 中被调用以判定是否减伤，Mixin 注入两侧（无 `client`/`server` 分离声明），确保单机与多人联机一致。

### 6. 盾反（Shield Parry）

举盾后短时间内成功格挡攻击，可触发「盾反」，实现低成本弹攻击者的操作反馈。

**触发条件：**

- 玩家举起盾牌后的 **`parryWindowTicks`（默认 10 tick）内**，成功触发 Forge 的 `ShieldBlockEvent` 事件（即格挡判定成立）
- 当前不处于盾反冷却（冷却为自定义计时，**不占用原版物品冷却**）
- 受损的伤害类型不携带 `shiledattack:unparryable` tag（见下文「无法盾反的伤害类型」）

**盾反效果：**

| 效果 | 说明 |
|------|------|
| 不消耗盾牌耐久 | 通过 `event.setShieldTakesDamage(false)`，本次格挡不扣耐久、不会碎裂 |
| 击退攻击者 | 水平力 = `伤害 ÷ 碰撞体积(宽×高) × parryKnockbackMul`，体型越大越难被推开，并附加 `parryKnockUp` 上抛力度 |
| 播放铁砧音效 | `block.anvil.hit`，音量由 `parrySoundVolume` 控制 |
| 进入冷却 | 冷却时长由 `parryCooldownSeconds`（单位秒）控制，期间无法再次盾反 |

**冷却就绪提示：**当盾反冷却结束后（CD 由满到就绪的那一刻），为玩家本地播放**原版按钮音效** `ui.button.click`（音量同样受 `parrySoundVolume` 控制）作为「可以再次盾反」的提示。

**HUD 指示：**盾反就绪时，在玩家**副手栏左侧**绘制一个护盾图标；处于冷却期间图标隐藏。图标锚定副手栏位渲染，跟随左右手配色自动定位，仅在副手持有盾牌且就绪时显示。

**无法盾反的伤害类型（数据驱动 tag）：**

仿照原版 `minecraft:is_projectile` 这类 damage_type tag 的做法，本模组使用**数据驱动 tag `shiledattack:unparryable`** 决定哪些伤害类型无法被盾反。判定方式为**直接读取伤害来源的 damage_type 是否携带该 tag**（`DamageSource.is(tag)`），而不是从 config 数组读取。这样整合包作者、数据包、KubeJS 都能在运行时动态增删。

Tag 文件位置：`data/shiledattack/tags/damage_type/unparryable.json`

```json
{
  "replace": false,
  "values": [
    "#minecraft:is_explosion"
  ]
}
```

- `values` 中每项是一个 `damage_type` 的 ID，或一个以 `#` 开头的 tag（表示「所有属于该 tag 的伤害类型」）
- 默认阻止爆炸类伤害（`#minecraft:is_explosion`），可自行改删
- 例如想连投射物也无法盾反，追加 `"#minecraft:is_projectile"`
- 留空 `"values": []` 则所有可格挡伤害都能被盾反

**KubeJS 回传事件（可选）：**

安装 [KubeJS](https://modrinth.com/mod/kubejs) 后，本模组会在每次成功盾反时向脚本回传 `ParryEvents.parried` 服务端事件：

```js
ParryEvents.parried(event => {
    // event.player       盾反玩家（ServerPlayer）
    // event.attacker     被盾反击退的攻击者实体（可能为 null）
    // event.damageSource 被格挡的伤害来源
    // event.blockedDamage 被盾反格挡的伤害量
    console.info(`Player ${event.player?.getName()} parried ${event.attacker?.getName()} for ${event.blockedDamage}`);
});
```

> 事件类由模组提供的 KubeJS 插件注册，KubeJS 通过 `kubejs.plugins.txt` 懒加载该插件；未安装 KubeJS 时模组仍可正常运行，只是不触发回调。

### 7. 攻击不打断疾跑/游泳（Sprint Attacks）

移植自 [combat-nouveau](https://github.com/fuzs/combat-nouveau) 的 `sprintAttacks` 特性。原版 `Player.attack()` 在攻击命中应用疾跑击退加成后会调用 `setSprinting(false)` 停止疾跑——这也是水下攻击生物时每次都会中断游泳的原因。

本模组通过 Mixin 在攻击前记录 sprint 状态，在原版停止疾跑后立即恢复：

```java
@Mixin(Player.class)
public class PlayerMixin extends LivingEntity {
    @Inject(method = "attack", at = @At("HEAD"))
    private void shiledattack$recordSprint(Entity target, CallbackInfo ci) {
        this.shiledattack$sprintsDuringAttack = this.isSprinting();
    }

    @Inject(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;setSprinting(Z)V",
            shift = At.Shift.AFTER))
    private void shiledattack$restoreSprint(Entity target, CallbackInfo ci) {
        if (Config.sprintAttacks && this.shiledattack$sprintsDuringAttack) {
            this.setSprinting(true);
        }
        this.shiledattack$sprintsDuringAttack = false;
    }
}
```

**效果：**

| 场景 | 行为 |
|------|------|
| 陆地疾跑中攻击 | 保持疾跑，不损失速度 |
| 水下游泳中攻击 | 保持游泳状态，不被迫停下 |
| 未疾跑时攻击 | 无影响（与原版一致） |

> 服务端侧生效：Mixin 注入两侧，确保单机与多人联机一致。

### 8. 双手武器

物品标签 `shiledattack:is_hands` 标记双手武器。主手持有该标签物品时，副手物品仍留在槽位，但第一人称与第三人称均不显示副手，副手的物品使用、方块交互、实体交互被禁止，也无法按 F 把双手武器换到副手。双手武器若直接放在副手，同样不能通过副手右键使用或交互。

副手物品带有 `shiledattack:can_hands_use` 时是例外：即使主手为双手武器，副手仍可显示和使用。潜行自动举盾、攻击后重新举盾及盾反就绪图标也遵守这条规则。双手武器判定不会移动或删除副手物品，也不涉及副手交替攻击。

两个标签默认均为空，可通过数据包或 KubeJS 的物品标签功能添加。对应文件路径为：

```text
data/shiledattack/tags/items/is_hands.json
data/shiledattack/tags/items/can_hands_use.json
```

例如，将大剑加入 `is_hands.json`：

```json
{
  "replace": false,
  "values": ["yourmod:greatsword"]
}
```

需要双手持武器时仍可使用的副手物品，可加入 `can_hands_use.json`。原 `offhandattack:*` 标签不会被本模组读取，迁移数据包时需要改为 `shiledattack:*`。

### 8.5 双持武器

主手物品带有 `shiledattack:dual_wield` 标签时，一次左键攻击会在命中后追加一次副手攻击：先结算主手武器的伤害，再在服务端瞬态交换主副手，以副手武器重放一次原版攻击。**两次伤害分别来自主手与副手武器**；副手武器在这次攻击中就是真正的“当前主手”，因此物品回调、属性、附魔、暴击、击退、耐久消耗、音效以及命中后处理（例如 `caverns_and_chasms:silver_sword` 的额外魔法伤害）都会正常触发。

**触发条件：**

- 主手物品带 `shiledattack:dual_wield` 标签
- 副手物品能提供攻击力（空手、火把、盾牌等不会触发）
- 主手这一击确实造成了伤害（被格挡、无敌帧吃掉或被其它模组取消时不追加）

**时序：** 默认主手命中后 6 tick 结算副手一击。原版同一时刻只能播放一只手臂的挥击动画（`swingingArm` 是单值），主手挥击正好 6 tick，因此等它播完再切到副手，两段动画都完整；改小会截断主手动画，改为 0 则两击同一 tick 结算、只看到一次挥动。

**动画：** 副手一击会强制播放副手挥击动画。第一人称由 `ItemInHandRenderer` 读取 `swingingArm` 决定播放哪只手，第三人称由 `HumanoidModel#setupAttackAnimation` 读取同一字段，两者都会正常播放。由于原版 `LivingEntity#swing` 有“挥到一半不许重开”的限制，副手动画通过自定义包 `OffhandSwingMessage` 直接写入挥击状态，不依赖原版 animate 包。

**与其它功能的关系：**

- 副手一击沿用主手那一击的攻击冷却比例：既不因延迟而衰减成残废伤害，也不会让快速连点变成白送伤害
- 副手一击不重复结算锥形扩散与屏幕抖动，避免一次左键抖动两次
- 蓄力攻击同样会追加副手一击
- 副手武器在攻击中被打碎时，碎裂动画与音效落在副手而非主手
- 副手一击期间会真实交换主副手物品，攻击结束后立即换回；玩家的最终背包状态仍是主手武器在主手、副手武器在副手

Tag 文件位置：`data/shiledattack/tags/items/dual_wield.json`

```json
{
  "replace": false,
  "values": [
    "yourmod:dual_blade",
    "minecraft:iron_sword"
  ]
}
```

> 与双手武器（`is_hands`）互斥：双手武器会隐藏并禁用副手，两者不要同时加在同一件物品上。

### 8.6 禁止放入副手（Offhand Block Tag）

物品标签 `shiledattack:cannot_equip_offhand` 用于禁止指定物品进入副手栏位。带该标签的物品：

- 按 F 时不会与副手交换
- 无法通过背包界面点击、拖拽或快捷栏数字键放入副手槽
- 无法在背包中 Shift 快速移动到副手槽

该限制只作用于玩家的副手栏位，不影响主手、快捷栏、物品栏、盔甲栏与容器槽位。标签默认留空，可通过数据包或 KubeJS 添加：

```text
data/shiledattack/tags/items/cannot_equip_offhand.json
```

```json
{
  "replace": false,
  "values": ["yourmod:example_item"]
}
```

> 说明：该标签不拦截 `/item replace` 等直接写入副手槽的命令或模组 API，只保证正常游戏交互无法放入。

### 9. 锥形攻击范围

一次挥击除了命中准星目标外，还会命中前方锥形范围内的其他生物，最多 `coneMaxTargets` 个（含主目标）。

- 锥体跟随视线：抬头能打到头顶，低头能打到脚下
- 只有主手物品自身提供攻击力（武器/工具）时才启用锥形；空手、方块、火把，
  以及仅靠饰品/套装抬高总攻击力的物品都不会触发
- 前向距离直接取玩家的**实体交互距离**（Forge `entity_reach` 属性，创造模式含 +3），上限 6 格
- 水平 / 垂直半角独立配置，垂直默认更窄
- 额外目标按距离由近到远结算，伤害为 `主目标最终伤害 × coneDamageMultiplier`（默认 0.4）
- 剑类武器兼容横扫之刃：每级让该倍率 +0.1（I / II / III → 0.5 / 0.6 / 0.7）；
  同一目标不会吃两份完整伤害，后结算的原版横扫通常只补差额
- 长按攻击时，若准星没有指向任何实体，会在锥形范围内自动索敌最近目标
- 准星指向方块时不触发锥形索敌，避免打断挖掘
- 准星处绘制锥形范围指示器：两侧括号落在锥体边缘，渐变条表示蓄力进度（攻击间隔仍由原版准星指示条显示）
- 带攻击力的长按右键武器（没有 `bow_profiles` 配置时）也会用物品自身使用时长显示同一套蓄力指示器

### 10. 攻击屏幕抖动

攻击命中后给攻击者发送相机抖动：幅度随距离平方衰减，叠加总量有上限，避免连续命中时眩晕。

### 11. 蓄力攻击

主手物品带有 `shiledattack:charge_attack` 标签时，**长按左键蓄力，松开左键攻击**。

- 按住低于 `chargeMinHoldTicks` 视为普通点击，不吃蓄力加成
- 满蓄力时伤害为 `攻击力 × (1 + chargeDamageBonus)`
- 蓄力比例由**服务端计时**决定，客户端只上报开始/松开，无法伪造满蓄力
- 蓄力期间会阻止原版持续攻击与挖掘；换武器、打开界面、开始使用物品会放弃蓄力
- 蓄力攻击同样会触发锥形扩散与屏幕抖动
- 蓄力攻击可以触发**跳劈（下落暴击）**：与普通攻击相同的判定条件，倍率由 `chargeCriticalMultiplier` 控制，可用 `chargeCriticalEnabled` 关闭
- 蓄力命中会播放原版音效 `minecraft:entity.player.attack.crit`，并按蓄力比例放大屏幕抖动

**玩家蓄力速度属性：** `shiledattack:charge_speed`（范围 `0..1`，默认 `0`）。
它在武器自身档位之外再缩放蓄力耗时：

```text
实际耗时 = max(1, round(武器基础耗时 × (1 - 属性值)))
```

| 属性值 | 效果 |
|--------|------|
| `0` | 保持武器原始蓄力速度 |
| `0.5` | 蓄力耗时减半（速度约为原来的 2 倍） |
| `1.0` | 最快，最低 1 tick |

`min_hold` 与 `full_ticks` 按同一比例缩放，缩放后最低均为 1 tick。属性由服务端结算，
客户端同步值只用于 HUD 与手感预测。

```mcfunction
# 设置基础属性
/attribute @s shiledattack:charge_speed base set 0.5

# 查看当前值
/attribute @s shiledattack:charge_speed get
```

**蓄力属性优先级（高到低）：** 数据包 JSON → KubeJS 脚本 → 标签档位 → 全局配置。

标签文件位置：`data/shiledattack/tags/items/charge_attack.json`

```json
{
  "replace": false,
  "values": ["yourmod:greatsword"]
}
```

**方式一：数据包逐武器定义（最精确，`/reload` 生效）**

文件路径：`data/<命名空间>/charge_profiles/<物品路径>.json`

例如 `data/minecraft/charge_profiles/diamond_sword.json`：

```json
{
  "enabled": true,
  "min_hold": 4,
  "full_ticks": 30,
  "damage_bonus": 1.5
}
```

| 字段 | 说明 |
|------|------|
| `enabled` | 是否可蓄力（默认 `true`） |
| `min_hold` | 最短按住 tick，低于它视为普通点击（默认 `4`） |
| `full_ticks` | 满蓄力所需 tick（默认 `20`） |
| `damage_bonus` | 满蓄力额外倍率，`1.5` 表示满蓄力 2.5 倍伤害（默认 `1.0`） |

> JSON 可以覆盖标签判断：即使物品没有 `charge_attack` 标签，只要 JSON 写了
> `"enabled": true` 也能蓄力；反之 `"enabled": false` 可单独禁用某件武器。

**方式二：KubeJS 启动脚本注册**

```js
// startup_scripts/charge_profiles.js
ChargeProfiles.register('cortescombat:greatsword', {
    min_hold: 4,
    full_ticks: 30,
    damage_bonus: 1.5
})

// 关闭某件武器的蓄力
ChargeProfiles.register('minecraft:stick', { enabled: false })
```

**方式三：标签档位（最简）**

在 `charge_attack` 总标签的基础上，再加入以下子标签之一即可套用档位参数：

| 标签 | 默认满蓄力 | 默认加成 |
|------|-----------|---------|
| `shiledattack:charge_attack/light` | 12 tick | +0.5（1.5 倍） |
| `shiledattack:charge_attack/heavy` | 32 tick | +1.8（2.8 倍） |

档位参数可在配置文件中调整：`chargeLightFullTicks`、`chargeLightBonus`、
`chargeHeavyFullTicks`、`chargeHeavyBonus`。

```json
{
  "replace": false,
  "values": ["yourmod:greatsword"]
}
```

> 未加档位标签时，使用全局配置 `chargeFullTicks` / `chargeDamageBonus`。
> 服务端会把最终解析结果同步给客户端，HUD 与结算始终一致。

**KubeJS 事件（可修改伤害）：**

```js
ChargeAttackEvents.attacked(event => {
    // event.player       攻击者（ServerPlayer）
    // event.target       被攻击目标（空挥时为 null）
    // event.item         使用的武器
    // event.chargeRatio  0..1 蓄力比例
    event.damage *= 1.2   // 修改本次伤害
    // event.cancel()     // 取消本次伤害
})
```

### 12. 穿草攻击（Attack Through Plants）

玩家手持带 `shiledattack:attack_through_plants` 标签的物品时，攻击准星可以穿过草、花等植物，直接选中并攻击植物后面的生物。

- 只影响**实体选中**：准星后面没有实体时，仍然正常对着植物挖掘，方块破坏逻辑不变
- 支持原版草、高草、蕨、花、树苗、作物、甘蔗、竹子、藤蔓等常见植物
- 服务端原版只校验攻击距离、不做视线遮挡检查，因此该功能为纯客户端改动
- 主手或副手带标签均可触发（兼容双持副手追击）

Tag 文件位置：`data/shiledattack/tags/items/attack_through_plants.json`

```json
{
  "replace": false,
  "values": [
    "minecraft:diamond_sword",
    "mymod:skill_sword"
  ]
}
```

也可以用 KubeJS 动态添加（`server_scripts`）：

```js
ServerEvents.tags('item', event => {
    event.add('shiledattack:attack_through_plants', 'minecraft:diamond_sword')
})
```

模组植物如果没继承原版 `BushBlock`，可以额外加入方块标签
`data/shiledattack/tags/blocks/pierceable_plants.json`，使其也能被穿过：

```json
{
  "replace": false,
  "values": [
    "mymod:tall_custom_grass"
  ]
}
```

### 13. 弓蓄力进度条

拉弓时在准星两侧显示与蓄力武器共用的进度条，并复用锥形指示器的左右括号作为外框，
满弓时播放一次
`minecraft:ui.button.click`。该功能完全由数据包配置驱动，不在代码里写死物品列表。

进度使用 `getTicksUsingItem()` 的**有效 tick**，不是弓的 `getUseDuration()`（原版返回
`72000`）。每件物品的满弓阈值单独配置：

```text
进度 = min(1, 有效 tick / full_draw_ticks)
```

数据包路径为 `data/<物品命名空间>/bow_profiles/<物品路径>.json`，例如：

```text
data/tide/bow_profiles/starlight_bow.json
```

```json
{
  "full_draw_ticks": 20
}
```

`full_draw_ticks` 是满弓所需的有效 tick。拉弓速度属性会加速有效 tick 的累计，
因此不需要在这里重复乘速度倍率。没有配置文件的物品不会显示弓进度条，也不会播放满弓提示音。
服务端会在登录和 `/reload` 后把解析结果同步给客户端 HUD。

内置默认值（均为 `20`）：

- `minecraft:bow`
- `tide:starlight_bow`
- `alexsmobsdelight:banana_bow`
- `ec_ad:rib_bow`
- `ec_ad:sculk_bow`
- `royalvariations:royal_bow`
- `hedges_bestiary:endgelic_judgement`
- `cataclysm:cursed_bow`

`species:crankbow` 是持续连射式武器，不存在“拉满释放”状态，未加入默认配置。

## 配置

配置文件位于 `config/shiledattack-common.toml`：

| 配置项 | 类型 | 默认值 | 说明 |
|--------|------|--------|------|
| `enabled` | boolean | `true` | 启用盾牌自动收放功能 |
| `holdAttackButton` | boolean | `true` | 启用长按自动攻击功能 |
| `sneakAutoShield` | boolean | `true` | 启用潜行自动举盾功能 |
| `shieldDelayOverride` | boolean | `true` | 启用盾牌举起延迟覆盖（Mixin） |
| `shieldRaiseDelay` | int | `0` | 盾牌举起延迟 tick 数（0=瞬间格挡，5=原版） |
| `parryEnabled` | boolean | `true` | 启用盾反功能 |
| `parryWindowTicks` | int | `10` | 盾反判定时间（单位 tick，举盾后该时长内可触发盾反） |
| `parryCooldownSeconds` | double | `3.0` | 盾反冷却时间（单位秒） |
| `parryKnockbackMul` | double | `1.0` | 盾反击退力倍率（伤害 ÷ 碰撞体积 × 该值） |
| `parryKnockbackMin` | double | `0.4` | 盾反击退的最小水平速度 |
| `parryKnockbackMax` | double | `4.0` | 盾反击退的最大水平速度 |
| `parryKnockUp` | double | `0.35` | 盾反时施加给攻击者的上抛力度 |
| `parrySoundVolume` | double | `1.0` | 盾反铁砧音效音量 |
| `coneAttackEnabled` | boolean | `true` | 启用锥形攻击范围 |
| `coneHorizontalAngle` | double | `35.0` | 锥体水平半角（度） |
| `coneVerticalAngle` | double | `30.0` | 锥体垂直半角（度） |
| `coneMaxTargets` | int | `3` | 单次挥击最多命中数（含主目标） |
| `coneDamageMultiplier` | double | `0.4` | 锥形额外目标伤害倍率（剑类每级横扫之刃 +0.1） |
| `attackShakeEnabled` | boolean | `true` | 攻击命中时是否抖动屏幕 |
| `attackShakeDegrees` | double | `1.6` | 抖动幅度（度，近距离） |
| `attackShakeTicks` | int | `5` | 抖动持续 tick 数 |
| `attackShakeReach` | double | `16.0` | 抖动生效距离（格） |
| `chargeShakeMultiplier` | double | `1.8` | 满蓄力时的抖动倍率（1.0 = 与普通攻击相同） |
| `chargeAttackEnabled` | boolean | `true` | 启用蓄力攻击 |
| `chargeMinHoldTicks` | int | `4` | 判定为蓄力的最短按住 tick |
| `chargeFullTicks` | int | `20` | 满蓄力所需 tick |
| `chargeDamageBonus` | double | `1.0` | 满蓄力额外伤害倍率（1.0 = 双倍） |
| `chargeLightFullTicks` | int | `12` | 轻档满蓄力 tick |
| `chargeLightBonus` | double | `0.5` | 轻档满蓄力额外倍率 |
| `chargeHeavyFullTicks` | int | `32` | 重档满蓄力 tick |
| `chargeHeavyBonus` | double | `1.8` | 重档满蓄力额外倍率 |
| `chargeCriticalEnabled` | boolean | `true` | 蓄力攻击能否触发跳劈（下落暴击） |
| `chargeCriticalMultiplier` | double | `1.5` | 跳劈伤害倍率 |
| `sprintAttacks` | boolean | `true` | 攻击不打断疾跑/游泳状态 |
| `dualWieldEnabled` | boolean | `true` | 启用双持武器：主手带 `dual_wield` 标签时追加副手攻击 |
| `dualWieldOffhandDelayTicks` | int | `6` | 主手命中后延迟多少 tick 结算副手一击（6 = 等主手挥击播完，0 = 同 tick） |
| `piercePlantsEnabled` | boolean | `true` | 启用穿草攻击：手持带 `attack_through_plants` 标签的物品时准星可穿过植物选中实体 |

前四个功能相互独立，可单独开关。`shieldRaiseDelay` 仅在 `shieldDelayOverride=true` 时生效。
盾反相关配置仅需 `parryEnabled=true` 即生效；`parryWindowTicks` 单位为 tick，`parryCooldownSeconds` 单位为秒。
锥形索敌距离不再由 `coneReach` 配置决定，旧配置中的该键会被忽略；距离随玩家实体交互距离变化。

## 技术实现

### 盾牌检测

通过 `forge:tools/shields` 物品标签识别盾牌，兼容各类模组添加的盾牌：

```java
TagKey<Item> SHIELD_TAG = TagKey.create(Registries.ITEM,
    new ResourceLocation("forge", "tools/shields"));
```

### 事件驱动

使用 `ClientTickEvent` 的 `START` 与 `END` 两个阶段实现跨阶段的状态传递：

- **Phase.START**：检测攻击键按下，执行盾牌释放与自动攻击
- **Phase.END**：检测使用键仍按下，重新举起盾牌

通过 `shieldWasReleased` 标志位在同一 tick 内传递状态，保证收盾→攻击→举盾的无缝衔接。

### 长按攻击逻辑

每 tick 检查攻击冷却进度，冷却满且对准实体时调用 `MultiPlayerGameMode.attack()` 发送攻击数据包：

```java
if (mc.player.getAttackStrengthScale(0.5F) >= 1.0F) {
    if (mc.hitResult instanceof EntityHitResult entityHitResult) {
        mc.gameMode.attack(mc.player, entityHitResult.getEntity());
        mc.player.swing(InteractionHand.MAIN_HAND);
        mc.player.resetAttackStrengthTicker();
    }
}
```

## 项目结构

```
src/main/java/com/shiledattack/
├── ShiledAttackMod.java                  # 模组主类，注册配置
├── Config.java                           # Forge 配置定义（含盾反配置）
├── ShiledAttackTags.java                 # 数据驱动 damage_type tag（unparryable）
├── OffhandRestrictions.java              # 禁止放入副手栏位的物品 tag 判定
├── OffhandRestrictionEvents.java         # 拦截 F 键主副手交换
├── ParryHandler.java                     # 服务端盾反逻辑（触发判定/击退/冷却/音效）
├── ShieldUtil.java                       # 盾牌物品 tag 检测工具
├── event/
│   └── ShieldParriedEvent.java           # 盾反触发时广播的自定义 Forge 事件
├── combat/
│   └── PlantPiercing.java                # 穿草攻击的物品/方块标签与植物判定
├── kubejs/
│   ├── KubeJSParryPlugin.java            # KubeJS 插件（注册事件组并转发 Forge 盾反事件）
│   ├── ParryEvents.java                  # KubeJS 事件组（ParryEvents.parried）
│   └── ShieldParriedEventJS.java         # KubeJS 事件对象（player/attacker/damageSource/blockedDamage）
├── client/
│   └── handler/
│       ├── ShieldAutoHandler.java        # 客户端核心逻辑（自动收放/长按攻击/潜行举盾）
│       ├── ParryHudRenderer.java         # 客户端 HUD 盾反就绪图标渲染
│       └── PlantPiercingPick.java        # 穿草攻击：植物后实体的准星重算
├── network/
│   ├── ParryNetwork.java                 # SimpleChannel 网络通道与包注册
│   ├── ParryCooldownMessage.java         # 冷却剩余时间同步包
│   └── ClientParryState.java             # 客户端冷却状态缓存
└── mixin/
    ├── MixinTicksConst.java              # 取消盾牌举起 5 tick 延迟（@ModifyConstant）
    ├── OffhandSlotMixin.java             # 禁止受限物品进入副手槽（Slot#mayPlace）
    ├── PlayerMixin.java                  # 攻击不打断疾跑/游泳（移植自 combat-nouveau）
    └── client/
        └── PlantPiercingPickMixin.java   # 穿草攻击：GameRenderer#pick 结束后重选实体

src/main/resources/
├── shiledattack.mixin.json               # Mixin 配置（声明 Mixin 类与 refmap）
├── kubejs.plugins.txt                    # 声明 KubeJS 插件类（懒加载，可选）
├── data/shiledattack/tags/damage_type/
│   └── unparryable.json                  # 无法盾反的伤害类型 tag（数据驱动）
├── data/shiledattack/tags/items/
│   ├── attack_through_plants.json        # 可穿草攻击的物品 tag（默认留空）
│   └── cannot_equip_offhand.json         # 禁止放入副手栏位的物品 tag（默认留空）
├── data/shiledattack/tags/blocks/
│   └── pierceable_plants.json            # 额外可穿透的方块 tag（默认留空）
├── assets/shiledattack/textures/gui/
│   └── parry_shield.png                  # 盾反 HUD 图标
└── META-INF/
    └── mods.toml                         # Forge 模组元数据（含可选的 kubejs 依赖）
```

## 构建

```bash
./gradlew build
```

构建产物位于 `build/libs/`。

> **KubeJS 编译依赖（可选）**：`kubejs.*` 相关类只在编译时需要，模组核心运行逻辑不依赖 KubeJS。`libs/` 下需放置官方映射（official 1.20.1）的 `kubejs-forge` 与 `rhino-forge` jar 作为 `compileOnly`，它们不会被打进最终产物，运行时由真实安装的 KubeJS 模组提供。

## Mixin 集成

本项目使用 [MixinGradle](https://github.com/SpongePowered/MixinGradle) + SpongePowered Mixin 0.8.5 实现字节码注入。关键集成点：

- **build.gradle**：`buildscript` 引入 `mixingradle:0.7-SNAPSHOT`，`apply plugin: 'org.spongepowered.mixin'`，`mixin {}` 块声明 refmap 与 config
- **annotationProcessor**：`org.spongepowered:mixin:0.8.5:processor` 编译期生成 refmap（Mojmap → SRG 映射）
- **jar manifest**：`TweakClass=org.spongepowered.asm.launch.MixinTweaker` + `MixinConfigs=shiledattack.mixin.json`
- **refmap 验证**：`isBlocking` → SRG `m_21254_()Z`，确保生产环境 Mixin 命中目标方法
