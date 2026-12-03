package net.azisaba.azisabaachievements.cli.commands

import kotlinx.cli.ArgType
import kotlinx.cli.ExperimentalCli
import kotlinx.cli.Subcommand
import kotlinx.cli.default
import kotlinx.cli.required
import net.azisaba.azisabaachievements.api.Key
import net.azisaba.azisabaachievements.cli.CLIMain
import net.azisaba.azisabaachievements.cli.Colors
import net.azisaba.azisabaachievements.cli.ExtraArgType
import net.azisaba.azisabaachievements.cli.Log
import net.azisaba.azisabaachievements.cli.achievement.CLIAchievementManager

@OptIn(ExperimentalCli::class)
object CommandCreate : Subcommand("create", "Creates a new achievement") {
    private val key by option(ArgType.String, shortName = "k", description = "The key of the achievement").required()
    private val point by option(ArgType.Int, shortName = "p", description = "The point of the achievement").required()
    private val stat by option(ArgType.String, shortName = "s", description = "The key of the stat (omit for an achievement that is only unlocked directly)")
    private val threshold by option(ExtraArgType.Long, shortName = "t", description = "The threshold compared with the stat value").default(1L)

    override fun execute() {
        CLIMain.init()
        val keyKey = Key.key(key)
        val statKey = stat?.let { Key.key(it) }
        CLIAchievementManager.createAchievement(keyKey, statKey, threshold, point)
            .whenComplete { data, throwable ->
                if (throwable != null) {
                    Log.error("Failed to create achievement: ${throwable.message}")
                    return@whenComplete
                }
                Log.info("Created achievement: ${Colors.YELLOW}${data.key}${Colors.RESET} (ID: ${Colors.YELLOW}${data.id})")
            }
    }
}
