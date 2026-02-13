package com.hybristools.index.cli

import picocli.CommandLine
import picocli.CommandLine.Command

@Command(
    name = "hybris-index",
    mixinStandardHelpOptions = true,
    version = ["hybris-index 0.1.0"],
    description = ["Hybris type system and bean index service"],
    subcommands = [
        StatusCommand::class,
        BuildCommand::class,
        QueryCommand::class,
        ServeCommand::class,
        CommandLine.HelpCommand::class
    ]
)
class RootCommand : Runnable {
    override fun run() {
        CommandLine(this).usage(System.out)
    }
}
