# Titan 烟裙与地面尘幕 · Ember.42

本实验分支提供独立的核爆视觉预览。预览不挖坑、不造成伤害，也不修改世界时间或天气。演示中的弹坑由录制场地单独生成。画面包含强闪光和镜头震动。

## 复现

在客户端输入 `/slotitan start 400`，按玩家的水平朝向在前方 400 格、玩家所在高度生成效果。山谷对比建议先用 `/slotitan at x y z` 指定同一个地面坐标，再固定镜头。用 `/slotitan seek 12` 跳到第 12 秒，用 `/slotitan stop` 停止。

需要多人同步时，具有权限等级 2 的操作者可用 `/slotitanall at x y z` 和 `/slotitanall stop`。指令只向当前维度支持该通道的玩家广播。客户端同时维护一个预览，新事件会替换旧事件。

## 观察重点

短时尘幕随冲击波扫过，长时烟裙留在蘑菇云根部。尘幕前沿按圆形向外推进，速度从每秒 170 格降到 85 格，在 1000 格结束。地表高度优先取近景数据，远处可借助 Voxy。观察山谷出口的扩散，以及背坡和坑沿是否出现整段缺口。

- Ember.40 将烟裙分成贴地推进、中层挤压、上缘回卷破碎三个区域，靠近蘑菇柄的烟向内卷吸。
- Ember.41 在局部引入切向错动，修正竖向拉伸并旋转细纹采样，减轻纵向拉丝。
- Ember.42 只将贴地尘纹和表面细节的采样坐标除以 1.30。纹理特征放大 30%，保留 41 的主体范围、运动、密度及光照参数。建议对照爆后 8–14 秒和 20–26 秒的地面视角，检查烟纹能否跟随大烟团翻卷。

实现位于 [titan.frag](../../src/main/resources/assets/sablelightoverhaul/embercloud/titan.frag)。[TitanTiming](../../src/main/java/dev/sablelightoverhaul/client/TitanTiming.java) 管理视觉时间和屏幕效果，[TitanGround](../../src/main/java/dev/sablelightoverhaul/client/TitanGround.java) 提供地形数据。

## Photon 与验收范围

Photon 的云层清退及局部照明依赖支持 `sloTitanOpening` 和 `sloTitanLight` 的适配包。目录内的两个 Python 脚本仅适用于相应的实验包结构。先以 `photon_titan.py` 处理 Photon + SLO ZIP，再把中间包解压到含 shaders 子目录的目录，用 `photon_titan06.py` 从该目录生成独立 P0.6 ZIP。两步都要求输出文件尚不存在。请保留原包，遇到源码匹配失败时先核对版本。

42 的视觉验收依据为 41 与 42 同机位的 360 帧离屏近景对照。山谷 90 秒 Photon P0.6 + Voxy 实录使用 40，分地面和俯视各 45 秒。42 尚未做同场实录或性能对照。此提交只收录 Titan 及必要依赖，未包含装甲联测、其他待提交实验或视频。独立快照通过 19 项 Titan 测试及 5 项 Embercloud 回归测试，离屏 OpenGL 已编译 Titan 和两种合成路径。

验收着色器的 SHA-256 为 `B04EC52C5EEF6A84CAB93DB720D1BA0751DB0E89C436A48EDBC362819944BC29`。
