package com.hybristools.index

import com.hybristools.index.cli.RootCommand
import picocli.CommandLine
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val exitCode = CommandLine(RootCommand()).execute(*args)
    exitProcess(exitCode)
}
