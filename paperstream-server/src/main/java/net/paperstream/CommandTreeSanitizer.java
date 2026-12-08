package net.paperstream;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.LongArgument;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.CustomSuggestion;

// Plugins haengen im AsyncPlayerSendCommandsEvent rohe Brigadier-Knoten ein, die das 26.4-Paket nicht kennt
public final class CommandTreeSanitizer {

    private CommandTreeSanitizer() {
    }

    public static <S> void sanitize(final CommandNode<S> root) {
        sanitize(root, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static <S> void sanitize(final CommandNode<S> parent, final Set<CommandNode<S>> seen) {
        if (!seen.add(parent)) {
            return;
        }
        final List<CommandNode<S>> children = new ArrayList<>(parent.getChildren());
        for (final CommandNode<S> child : children) {
            CommandNode<S> current = child;
            if (child instanceof final ArgumentCommandNode<S, ?> arg && needsRebuild(arg)) {
                current = rebuild(arg);
                parent.removeCommand(child.getName());
                parent.addChild(current);
            }
            sanitize(current, seen);
        }
    }

    private static boolean needsRebuild(final ArgumentCommandNode<?, ?> arg) {
        if (!(arg.getType() instanceof SerializableArgument.BrigadierWrapper<?>)) {
            return true;
        }
        return arg.getCustomSuggestions() != null && !validSuggestions(arg);
    }

    private static boolean validSuggestions(final ArgumentCommandNode<?, ?> arg) {
        try {
            CustomSuggestion.unwrapOrThrow(arg.getCustomSuggestions());
            return true;
        } catch (final RuntimeException e) {
            return false;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <S> CommandNode<S> rebuild(final ArgumentCommandNode<S, ?> arg) {
        final RequiredArgumentBuilder<S, ?> builder = RequiredArgumentBuilder.argument(arg.getName(), (ArgumentType) convert(arg.getType()));
        builder.requires(arg.getRequirement());
        if (arg.getCommand() != null) {
            builder.executes(arg.getCommand());
        }
        if (arg.getRedirect() != null) {
            builder.forward(arg.getRedirect(), arg.getRedirectModifier(), arg.isFork());
        }
        if (arg.getCustomSuggestions() != null && validSuggestions(arg)) {
            builder.suggests((com.mojang.brigadier.suggestion.SuggestionProvider) arg.getCustomSuggestions());
        }
        final CommandNode<S> node = builder.build();
        for (final CommandNode<S> grandChild : arg.getChildren()) {
            node.addChild(grandChild);
        }
        return node;
    }

    private static ArgumentType<?> convert(final ArgumentType<?> type) {
        if (type instanceof SerializableArgument.BrigadierWrapper<?>) {
            return type;
        }
        if (type instanceof final StringArgumentType s) {
            return switch (s.getType()) {
                case SINGLE_WORD -> StringArgument.word();
                case QUOTABLE_PHRASE -> StringArgument.string();
                case GREEDY_PHRASE -> StringArgument.greedyString();
            };
        }
        if (type instanceof BoolArgumentType) {
            return BooleanArgument.bool();
        }
        if (type instanceof final IntegerArgumentType i) {
            return IntegerArgument.integer(i.getMinimum(), i.getMaximum());
        }
        if (type instanceof final LongArgumentType l) {
            return LongArgument.longArg(l.getMinimum(), l.getMaximum());
        }
        if (type instanceof final FloatArgumentType f) {
            return FloatArgument.floatArg(f.getMinimum(), f.getMaximum());
        }
        if (type instanceof final DoubleArgumentType d) {
            return DoubleArgument.doubleArg(d.getMinimum(), d.getMaximum());
        }
        // unbekannter Typ: als freier Text senden, der Server prueft beim Ausfuehren selbst
        return StringArgument.greedyString();
    }
}
