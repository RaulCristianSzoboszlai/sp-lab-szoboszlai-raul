package com.shotboard.commands;

import com.shotboard.models.Shot;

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
