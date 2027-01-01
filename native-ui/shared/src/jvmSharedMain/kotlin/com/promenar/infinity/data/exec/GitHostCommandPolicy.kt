package com.promenar.infinity.data.exec

import java.util.Locale

/** Git 结构化调用共享命令与参数约束。 */
internal object GitHostCommandPolicy {
    private val blocked = setOf(
        "upload-pack", "receive-pack", "exec-path", "ext-diff", "textconv", "filters",
        "template", "separate-git-dir", "recurse-submodules", "recursive", "config-env",
        "output", "open-files-in-pager", "helper", "difftool", "no-index", "gpg-sign",
        "sign", "verify-signatures", "edit", "exec", "pathspec-from-file", "output-directory",
        "object-format", "reference", "reference-if-able", "shared", "server-option", "unsafe-paths",
        "directory", "remote", "super-prefix", "prefix", "template-dir", "file", "exclude-from",
        "signed", "show-signature", "verify", "edit-description", "no-recurse-submodules", "push-option", "negotiation-tip",
        "contents", "add-file", "add-virtual-file", "exclude-standard", "exclude-per-directory", "follow-tags",
        "interactive", "edit-todo", "local-user",
    )
    private val exactLongOptionCommands = mapOf(
        "filter" to setOf("cat-file", "clone", "fetch", "rev-list"),
        "follow" to setOf("diff", "diff-files", "diff-index", "diff-tree", "log", "rev-list", "show"),
        "exclude" to setOf("for-each-ref", "log", "ls-files", "rev-list", "rev-parse", "shortlog", "show"),
        "verify" to setOf("rev-parse"),
    )
    private val writableConfig = setOf("user.name", "user.email", "init.defaultbranch")
    private val readableRefConfig = Regex("(?:remote\\.[a-z0-9_-]+\\.(?:url|pushurl)|branch\\.[a-z0-9_-]+\\.(?:remote|merge))")
    private val signingCommands = setOf("commit", "merge", "cherry-pick", "revert", "rebase", "tag")
    private val messageFileCommands = setOf("commit", "merge", "tag")
    private val pickaxeCommands = setOf("diff", "diff-files", "diff-index", "diff-tree", "log", "show")
    private val pullShortOptionsWithValues = setOf('s', 'S', 'X', 'j', 'o')
    private val strategyCommands = setOf("merge", "pull", "rebase")
    internal val builtInStrategies = setOf("ort", "recursive", "resolve", "octopus", "ours", "subtree")
    internal val booleanValues = setOf("true", "false", "yes", "no", "on", "off", "0", "1")
    internal val nonInteractiveRebaseModes = booleanValues + setOf("merges", "m")
    private val safeCommandConfig = setOf(
        "user.name", "user.email", "author.name", "author.email", "committer.name", "committer.email",
        "color.ui", "core.quotepath", "init.defaultbranch",
    )
    private val allowedCommands = setOf(
        "add", "apply", "archive", "blame", "branch", "cat-file", "check-ignore", "checkout", "cherry-pick",
        "clean", "clone", "commit", "config", "describe", "diff", "diff-files", "diff-index", "diff-tree",
        "fetch", "for-each-ref", "grep", "init", "log", "ls-files", "ls-remote", "ls-tree",
        "merge", "merge-base", "mv", "pull", "push", "rebase", "reflog", "remote", "reset", "restore",
        "rev-list", "rev-parse", "revert", "rm", "shortlog", "show", "show-ref", "stash",
        "status", "switch", "tag", "worktree",
    )

    private val optionsWithValues = setOf(
        "--origin", "--message", "--depth", "--shallow-since", "--shallow-exclude", "--filter",
        "--max-count", "--format", "--grep", "--author", "--since", "--until", "--strategy", "--strategy-option",
        "--color-moved-ws", "--diff-filter", "--exclude", "--set-upstream-to", "--sort",
        "--target", "--initial-branch", "--max-age", "--min-age", "--max-parents", "--min-parents", "--onto",
    )
    private val allowedLongOptions = optionsWithValues.map { it.removePrefix("--") }.toSet() + exactLongOptionCommands.keys + setOf(
        "quiet", "verbose", "porcelain", "short", "branch", "show-stash", "untracked-files",
        "ahead-behind", "no-ahead-behind", "renames", "no-renames", "ignored", "null", "stat", "summary",
        "name-only", "name-status", "numstat", "shortstat", "patch", "no-patch", "raw", "cached", "staged",
        "exit-code", "check", "binary", "full-index", "no-color", "color", "color-moved", "word-diff",
        "ignore-all-space", "ignore-space-change", "ignore-space-at-eol", "diff-algorithm",
        "oneline", "pretty", "decorate", "no-decorate", "graph", "all", "reverse", "first-parent", "no-merges",
        "merges", "topo-order", "date-order", "date", "ancestry-path", "abbrev-commit", "no-abbrev",
        "show-current", "list", "contains", "no-contains", "merged", "no-merged", "points-at", "no-track", "track",
        "bare", "mirror", "single-branch", "no-single-branch", "no-checkout", "no-tags", "tags", "progress", "no-progress",
        "prune", "prune-tags", "dry-run", "force", "force-with-lease", "force-if-includes", "set-upstream", "atomic",
        "delete", "no-edit", "no-gpg-sign", "ff", "ff-only", "no-ff", "squash", "no-commit", "abort", "continue",
        "skip", "amend", "allow-empty", "allow-empty-message", "signoff", "no-signoff", "no-verify-signatures",
        "update", "intent-to-add", "ignore-errors", "ignore-unmatch", "ours", "theirs", "conflict", "guess", "no-guess",
        "orphan", "detach", "keep", "hard", "soft", "mixed", "merge", "worktree", "index", "reject", "cached",
        "reverse", "no-renormalize", "refresh", "assume-unchanged", "no-assume-unchanged", "show-toplevel",
        "show-prefix", "is-inside-work-tree", "is-bare-repository", "is-inside-git-dir", "verify", "quiet", "short",
        "heads", "branches", "refs", "symref", "exit-code", "match", "exact-match", "always", "dirty", "broken",
        "abbrev", "object-only", "format", "all-match", "reflog", "no-reflog", "full-history", "simplify-merges",
        "rebase", "no-rebase", "autostash", "no-autostash", "quit", "keep-base", "force-rebase",
        "reapply-cherry-picks", "no-reapply-cherry-picks", "update-refs", "no-update-refs", "abbrev-ref",
        "symbolic-full-name", "is-shallow-repository", "git-dir", "git-common-dir", "absolute-git-dir",
        "unshallow", "remotes", "no-verify", "no-stat", "create-reflog", "no-create-reflog",
    )

    fun optionConsumesValue(command: String, option: String): Boolean = option in optionsWithValues || when (option) {
        "--branch" -> command == "clone"
        "-e" -> command == "grep"
        "-b" -> command in setOf("init", "clone", "checkout")
        "-B" -> command in setOf("clone", "checkout")
        "-c", "-C" -> command == "switch"
        "-m" -> command in setOf("commit", "merge", "tag")
        "-o" -> command == "clone"
        "-n" -> command in setOf("log", "show", "rev-list", "shortlog", "tag")
        "-S" -> command in pickaxeCommands || command == "blame"
        "-X" -> command in strategyCommands || command in setOf("cherry-pick", "revert")
        "-s" -> command in strategyCommands
        else -> false
    }

    fun validateArguments(arguments: List<String>) {
        requireHost(arguments.isNotEmpty(), "GIT_ARGUMENT", "请指定 Git 子命令。")
        var index = 0
        while (index < arguments.size) {
            val argument = arguments[index++]
            when {
                argument == "-C" || argument == "--git-dir" || argument == "--work-tree" -> {
                    requireHost(index < arguments.size, "GIT_ARGUMENT", "Git 路径参数缺少值。")
                    index++
                }
                argument.startsWith("-C") || argument.startsWith("--git-dir=") || argument.startsWith("--work-tree=") -> Unit
                argument.startsWith("-c") -> {
                    val pair = if (argument == "-c") arguments.getOrNull(index++).orEmpty() else argument.substring(2)
                    val separator = pair.indexOf('=')
                    val hasEquals = separator >= 0
                    val key = (if (hasEquals) pair.substring(0, separator) else pair).lowercase(Locale.ROOT)
                    val value = if (hasEquals) pair.substring(separator + 1) else ""
                    when (key) {
                        "core.pager" -> requireHost(
                            argument == "-c" && hasEquals && value == "cat", "GIT_OPTION_BLOCKED",
                            "Git 全局选项 -c 的 core.pager 仅接受分离写法（-c core.pager=cat）。" +
                                "可在子命令前使用 --no-pager 禁用分页。",
                        )
                        "commit.gpgsign" -> requireHost(
                            hasEquals && value == "false", "GIT_OPTION_BLOCKED",
                            "Git 全局选项 -c 的 commit.gpgsign 仅接受 false。",
                        )
                        "tag.gpgsign" -> requireHost(
                            hasEquals && value == "false", "GIT_OPTION_BLOCKED",
                            "Git 全局选项 -c 的 tag.gpgsign 仅接受 false。",
                        )
                        else -> requireHost(
                            key in safeCommandConfig, "GIT_OPTION_BLOCKED",
                            "Git 全局选项 -c 的配置键或值不在宿主执行白名单内。",
                        )
                    }
                }
                argument in setOf("--no-pager", "-P", "--literal-pathspecs", "--no-optional-locks") -> Unit
                argument in setOf("--version", "-v") && index == arguments.size -> return
                argument in allowedCommands -> {
                    validateSubcommand(argument, arguments.drop(index))
                    return
                }
                else -> throw HostToolException("GIT_OPTION_BLOCKED", "Git 子命令或全局选项不在宿主执行白名单内。")
            }
        }
        throw HostToolException("GIT_ARGUMENT", "请指定 Git 子命令。")
    }

    private fun validateSubcommand(command: String, arguments: List<String>) {
        if (command == "config") {
            val args = arguments.dropWhile { it == "--local" }
            val allowed = when {
                args.firstOrNull() in setOf("--get", "--get-all") -> args.size == 2 &&
                    args[1].lowercase(Locale.ROOT).let { it in writableConfig || readableRefConfig.matches(it) }
                args.size in 1..2 -> args.first().lowercase(Locale.ROOT) in writableConfig &&
                    args.drop(1).none { it.startsWith('-') }
                else -> false
            }
            requireHost(allowed, "GIT_OPTION_BLOCKED", "仓库配置键或操作不在宿主 Git 白名单内。")
            return
        }
        // 只有未被前一选项消耗的 -- 才结束选项解析。
        var index = 0
        while (index < arguments.size) {
            val argument = arguments[index++]
            if (argument == "--") {
                requireHost(arguments.drop(index).none { it.startsWith('-') && it != "-" },
                    "GIT_OPTION_BLOCKED", "用 ./ 指定前导字符为 - 的 Git 文件名。")
                break
            }
            val key = argument.substringBefore('=')
            val short = key.startsWith("-") && !key.startsWith("--")
            if (key.startsWith("--")) {
                val name = key.removePrefix("--")
                // 同样的拼写在没有精确选项的子命令里可能成为危险选项的缩写。
                val exactCommands = exactLongOptionCommands[name]
                val safe = if (exactCommands == null) blocked.none { it.startsWith(name) } else command in exactCommands
                requireHost(name in allowedLongOptions && safe,
                    "GIT_OPTION_BLOCKED", "Git 选项可能读取非受管配置或启动外部程序。")
            }
            if (short) {
                val firstOption = key.take(2)
                val flags = if (firstOption in setOf("-S", "-X") && optionConsumesValue(command, firstOption)) firstOption else key
                requireHost('I' !in flags && 'O' !in flags &&
                    !(command in messageFileCommands && 'F' in flags) &&
                    !(command in signingCommands && 'S' in flags) &&
                    !(command == "blame" && 'S' in flags && !flags.startsWith("-S")) &&
                    !(command == "rebase" && ('i' in flags || 'x' in flags)) &&
                    !(command == "grep" && 'f' in flags) &&
                    !(command == "archive" && 'o' in flags) &&
                    !(command in strategyCommands && 's' in flags && !flags.startsWith("-s")) &&
                    !(command in setOf("clone", "ls-remote") && 'u' in flags) &&
                    !(command in setOf("tag", "commit", "merge", "cherry-pick", "revert") && 'e' in flags) &&
                    !(command == "tag" && 's' in flags) &&
                    !(command == "clone" && 'c' in flags),
                    "GIT_OPTION_BLOCKED", "Git 短选项可能启动外部程序。")
            }
            val value = if (argument == key && optionConsumesValue(command, key)) {
                arguments.getOrNull(index++) ?: throw HostToolException("GIT_ARGUMENT", "Git 选项缺少值。")
            } else argument.substringAfter('=', "")
            if (command == "blame" && key != "-S" && argument == key && value.startsWith('-') && !value.startsWith("--")) {
                requireHost('S' !in value, "GIT_OPTION_BLOCKED", "Git blame 的祖先文件须由独立选项指定。")
            }
            if (key == "--strategy" || command in strategyCommands && key.startsWith("-s")) {
                val strategy = if (key.startsWith("-s") && key.length > 2) key.drop(2) else value
                requireHost(strategy in builtInStrategies,
                    "GIT_OPTION_BLOCKED", "宿主 Git 仅允许内置合并策略。")
            }
            if (command == "pull") {
                val rebaseMode = when {
                    key == "--rebase" -> value
                    short -> {
                        val firstValueOption = argument.drop(1).firstOrNull { it == 'r' || it in pullShortOptionsWithValues }
                        if (firstValueOption == 'r') argument.substringAfter('r') else ""
                    }
                    else -> ""
                }
                requireHost(rebaseMode.isEmpty() || rebaseMode.lowercase(Locale.ROOT) in nonInteractiveRebaseModes,
                    "GIT_OPTION_BLOCKED", "宿主 Git 仅允许非交互式变基。")
            }
        }
        requireHost(command != "worktree" || arguments.firstOrNull() == "list",
            "GIT_OPTION_BLOCKED", "宿主 Git 仅支持 worktree list。")
        requireHost(command != "remote" || arguments.firstOrNull() != "ext",
            "GIT_OPTION_BLOCKED", "宿主 Git 拒绝外部传输程序。")
    }

}

internal class HostToolException(val code: String, message: String) : IllegalArgumentException(message)

internal fun requireHost(condition: Boolean, code: String, message: String) {
    if (!condition) throw HostToolException(code, message)
}

private val toolEnvironmentKeys = setOf(
    "TERM", "NO_COLOR", "COLORTERM", "CLICOLOR", "CLICOLOR_FORCE", "TZ", "LANG", "LC_ALL", "LC_CTYPE",
    "COLUMNS", "LINES", "GIT_AUTHOR_NAME", "GIT_AUTHOR_EMAIL", "GIT_AUTHOR_DATE", "GIT_COMMITTER_NAME",
    "GIT_COMMITTER_EMAIL", "GIT_COMMITTER_DATE",
)

internal fun hostToolEnvironment(input: Map<String, String>): Map<String, String> =
    mapOf("PATH" to "/system/bin", "HOME" to "/dev/null", "LANG" to "C.UTF-8") + input.filter { (key, value) ->
        key in toolEnvironmentKeys && value.length <= 4096 && value.none(Char::isISOControl)
    }
