package com.hearingassistant;

import java.util.ResourceBundle;

import com.hearingassistant.cli.AnalyzeCommand;
import com.hearingassistant.cli.InitCommand;
import com.hearingassistant.cli.RulesCommand;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/** Entry point of the hearing-assistant CLI. */
@Command(
        name = "hearing",
        mixinStandardHelpOptions = true,
        version = "hearing-assistant 0.1.0",
        description = "仕様書・業務メモの曖昧な表現を検出し、現場担当者向けの確認事項（選択式）を生成します。",
        subcommands = {InitCommand.class, AnalyzeCommand.class, RulesCommand.class})
public final class App implements Runnable {

    @Spec
    CommandSpec spec;

    public static void main(String[] args) {
        System.exit(createCommandLine().execute(args));
    }

    /** Builds the command line with Japanese help texts and error handling. */
    public static CommandLine createCommandLine() {
        CommandLine cmd = new CommandLine(new App());
        cmd.setResourceBundle(ResourceBundle.getBundle("com.hearingassistant.messages"));
        cmd.setCaseInsensitiveEnumValuesAllowed(true);
        cmd.setExecutionExceptionHandler((ex, commandLine, parseResult) -> {
            commandLine.getErr().println("エラー：" + ex.getMessage());
            if (!(ex instanceof AppException)) {
                // Unexpected error: keep the stack trace for debugging.
                ex.printStackTrace(commandLine.getErr());
            }
            return 1;
        });
        applyJapaneseUsageHeadings(cmd);
        return cmd;
    }

    private static void applyJapaneseUsageHeadings(CommandLine cmd) {
        cmd.getCommandSpec().usageMessage()
                .synopsisHeading("使い方：")
                .descriptionHeading("%n")
                .parameterListHeading("%n引数：%n")
                .optionListHeading("%nオプション：%n")
                .commandListHeading("%nコマンド：%n");
        cmd.getSubcommands().values().forEach(App::applyJapaneseUsageHeadings);
    }

    @Override
    public void run() {
        // No subcommand given: show the usage.
        spec.commandLine().usage(spec.commandLine().getOut());
    }
}
