package net.sacredlabyrinth.phaed.simpleclans.state;

import java.util.List;
import java.util.concurrent.CompletionStage;

interface ClanStateCoordinator {

    CompletionStage<StateMutationResult> mutateClan(ClanStateCommand command);

    CompletionStage<StateMutationResult> mutateClans(List<ClanStateCommand> commands);

    CompletionStage<StateMutationResult> mutatePlayer(PlayerStateCommand command);
}
