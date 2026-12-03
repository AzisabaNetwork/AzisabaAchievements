package net.azisaba.azisabaachievements.cli.commands

import kotlinx.cli.ArgType
import kotlinx.cli.ExperimentalCli
import kotlinx.cli.Subcommand
import kotlinx.cli.default
import kotlinx.cli.required
import net.azisaba.azisabaachievements.api.Key
import net.azisaba.azisabaachievements.api.achievement.StatOperation
import net.azisaba.azisabaachievements.cli.CLIMain
import net.azisaba.azisabaachievements.cli.Colors
import net.azisaba.azisabaachievements.cli.ExtraArgType
import net.azisaba.azisabaachievements.cli.Log
import net.azisaba.azisabaachievements.cli.achievement.CLIAchievementManager
import java.util.UUID

@OptIn(ExperimentalCli::class)
object CommandStat : Subcommand("stat", "Updates a stat of a player") {
    private val uuid by option(ArgType.String, shortName = "p", description = "The UUID of the player").required()
    private val key by option(ArgType.String, shortName = "k", description = "The key of the stat").required()
    private val operation by option(ArgType.Choice<StatOperation>(), shortName = "o", description = "The operation").required()
    private val value by option(ExtraArgType.Long, shortName = "v", description = "The value (ignored by reset)").default(0L)

    override fun execute() {
        CLIMain.init()
        val uniqueId = UUID.fromString(uuid)
        val statKey = Key.key(key)
        CLIAchievementManager.updateStat(uniqueId, statKey, operation, value)
            .whenComplete { _, throwable ->
                if (throwable != null) {
                    Log.error("Failed to update stat: ${throwable.message}")
                    return@whenComplete
                }
                Log.info("Updated stat ${Colors.YELLOW}$key${Colors.RESET} of $uniqueId")
            }
    }
}
