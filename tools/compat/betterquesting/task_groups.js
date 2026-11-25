// Original BQ task groups can be alternatives; each group can contain several requirements.
const BQCustomTaskEvent = Java.loadClass('dev.ftb.mods.ftbquests.events.CustomTaskEvent')
const BQGroups = /* BQ_GROUPS */ {}

BQCustomTaskEvent.EVENT.register(event => {
  const task = event.getTask()
  const groups = BQGroups[String(task.getCodeString())]
  if (!groups) return
  const file = task.getQuestFile()
  const alternatives = groups.map(group => group.map(id => file.getTask(parseInt(id, 16))))
  task.setCheckTimer(20)
  task.setCheck((data, player) => {
    const team = data.teamData()
    if (alternatives.some(group => group.length && group.every(member => member && team.isCompleted(member)))) {
      data.setProgress(1)
    }
  })
})
