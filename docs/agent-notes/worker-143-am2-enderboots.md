# Worker notes: #143 Ars Magica 2 ender boots (2026-12-11)

Finding: on the SERVER the whole chain works. `AMEventHandler.onEntityJump` (translated) toggles only when `worldObj.isRemote`
(`Am2GravityFix`, loader, since 2026-11-06: AM2 predicts the flip on the client and sends ExProp command 4 = packet id 16 to the server).
Probe `tools/dev/server-scripts/am2-enderboots-packet.js` feeds that packet to `AMPacketProcessorServer.onServerPacketData`
(needs `FMLProxyPacket.mcc$setHandler(NetHandlerPlayServer)`, target SERVER): flipped false -> true, SkillData.For(player) present.
Potion ids are sane (agility 40, leap 41, entangled 35, none active), so the original "isPotionActive wrongly true" theory is false.
Earlier server probe (real jumpFromGround) showing "not flipped" was expected: the server no longer toggles on its own jump.
Left: the CLIENT half (LivingJumpEvent on the local player, `World.isRemote` true for the client world view, AMNetHandler.sendPacketToServer
delivering through the layer channel) cannot be tested headless. Compendium text/"unlocking the secrets" not examined.
Tooling trap: a server that hangs after the autostop watchdog dump keeps its lock slot; kill your own PID (not pkill).
