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
import net.azisaba.azisabaachievements.common.sql.DataProvider
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCli::class)
object CommandStatAll : Subcommand("statAll", "Updates a stat of everyone in the database") {
    private val key by option(ArgType.String, shortName = "k", description = "The key of the stat").required()
    private val operation by option(ArgType.Choice<StatOperation>(), shortName = "o", description = "The operation").required()
    private val value by option(ExtraArgType.Long, shortName = "v", description = "The value (ignored by reset)").default(0L)

    override fun execute() {
        CLIMain.init()
        val statKey = Key.key(key)
        val executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors() * 2)
        val start = System.nanoTime()
        val players = DataProvider.getAllPlayers(CLIAchievementManager.queryExecutor)
        players.forEach { pd ->
            executor.execute {
                CLIAchievementManager.updateStat(pd.id, statKey, operation, value)
                    .whenComplete { _, throwable ->
                        if (throwable != null) {
                            Log.error("Failed to update stat for ${pd.name}: ${throwable.message}")
                            return@whenComplete
                        }
                        Log.info("Updated stat ${Colors.YELLOW}$key${Colors.RESET} for ${pd.name}")
                    }
            }
        }
        executor.shutdown()
        executor.awaitTermination(10, TimeUnit.MINUTES)
        val time = (System.nanoTime() - start) / 1_000_000.0
        Log.info("Processed ${players.size} players in $time ms")
    }
}
