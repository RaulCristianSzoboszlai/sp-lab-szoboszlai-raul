package com.shotboard.commands;

import com.shotboard.models.Shot;

/**
 * Command pattern - ConcreteCommand participant: returns one shot (404 if it does not exist).
 */
public class GetShotByIdCommand implements Command<Shot> {

    private final CommandContext context;
    private final Long id;

    public GetShotByIdCommand(CommandContext context, Long id) {
        this.context = context;
        this.id = id;
    }

    @Override
    public Shot execute() {
        return context.requireShot(id);
    }
}
