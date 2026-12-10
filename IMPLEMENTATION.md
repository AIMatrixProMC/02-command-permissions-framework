# Implementation Notes

## What works now

- `@Command(name, permission, cooldown, usage, description)` marks handler methods with the signature `(CommandSender, String[])`.
- `CommandRegistry` reflects over registered objects, validates signatures, and wires every annotated method into its `plugin.yml` command.
- Permission nodes are enforced before invocation; `CommandRegistry.hasPermission` is the shared check helper.
- Per-player cooldowns are tracked per command, with `framework.cooldown.bypass` support and a readable remaining-seconds message.
- Tab completion suggests online player names for the first argument, filtered by the typed prefix.
- The sample `/hello [name]` command demonstrates discovery, permission checks, cooldowns, and tab completion.

## Next 5 steps

1. Add `@SubCommand` and typed `@Arg` parsing for player, duration, enum, and integer ranges.
2. Replace the per-player cooldown map with the persisted cooldown store described in the README.
3. Add a per-player command rate limiter for macro spam.
4. Build the LuckPerms-style snapshot permission cache with async refresh and invalidation.
5. Add the `CommandExecuteEvent` audit hook and command hot-reload.
