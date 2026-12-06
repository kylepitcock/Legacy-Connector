// Original BQ task groups can be alternatives; each group can contain several requirements.
const BQCustomTaskEvent = Java.loadClass('dev.ftb.mods.ftbquests.events.CustomTaskEvent')
const EventResult = Java.loadClass('dev.architectury.event.EventResult')
const BQGroups = /* BQ_GROUPS */ {}

BQCustomTaskEvent.EVENT.register(event => {
  const task = event.getTask()
  const groups = BQGroups[String(task.getCodeString())]
  if (!groups) return EventResult.pass()
  const file = task.getQuestFile()
  const alternatives = groups.map(group => group.map(id => file.getTask(parseInt(id, 16))))
  task.setCheckTimer(20)
  task.setCheck((data, player) => {
    const team = data.teamData()
    if (alternatives.some(group => group.length && group.every(member => member && team.isCompleted(member)))) {
      data.setProgress(1)
    }
  })
  return EventResult.pass()
})

const BQOres = /* BQ_ORES */ {}
if (Object.keys(BQOres).length) {
  const TagKey = Java.loadClass('net.minecraft.tags.TagKey')
  const Registries = Java.loadClass('net.minecraft.core.registries.Registries')
  const ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
  const BuiltIns = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
  BQCustomTaskEvent.EVENT.register(event => {
    const task = event.getTask()
    const rule = BQOres[String(task.getCodeString())]
    if (!rule) return EventResult.pass()
    const key = TagKey.create(Registries.ITEM, ResourceLocation.parse(rule.tag))
    task.setMaxProgress(rule.count)
    task.setCheckTimer(20)
    task.setCheck((data, player) => {
      const inv = player.getInventory()
      let found = 0
      for (let i = 0; i < inv.getContainerSize() && found < rule.count; i++) {
        const stack = inv.getItem(i)
        if (stack.isEmpty()) continue
        if (!rule.ignore_nbt && !stack.getComponentsPatch().isEmpty()) continue
        if (stack['is(net.minecraft.tags.TagKey)'](key) ||
            (rule.exemplar && String(BuiltIns.ITEM.getKey(stack.getItem())) === rule.exemplar)) found += stack.getCount()
      }
      if (found > data.getProgress()) data.setProgress(Math.min(rule.count, found))
    })
    return EventResult.pass()
  })
}

const BQDependencyTasks = /* BQ_DEPENDENCIES */ []
if (BQDependencyTasks.length) {
  BQCustomTaskEvent.EVENT.register(event => {
    const task = event.getTask()
    if (!BQDependencyTasks.includes(String(task.getCodeString()))) return EventResult.pass()
    task.setCheckTimer(20)
    task.setCheck((data, player) => {
      if (data.teamData().areDependenciesComplete(task.getQuest())) data.setProgress(1)
    })
    return EventResult.pass()
  })
}
