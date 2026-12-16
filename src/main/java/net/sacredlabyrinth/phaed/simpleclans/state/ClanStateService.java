package net.sacredlabyrinth.phaed.simpleclans.state;

import java.util.List;
import java.util.concurrent.CompletionStage;

import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.AddMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.AssignRankMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.CreateClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.DemoteMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.DisbandClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.PromoteMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.RemoveMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.SetTrustedMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.UpdateClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.UpdatePlayerMutation;

public interface ClanStateService {

    CompletionStage<StateMutationResult> createClan(CreateClanMutation mutation);

    CompletionStage<StateMutationResult> disbandClan(DisbandClanMutation mutation);

    CompletionStage<StateMutationResult> addMember(AddMemberMutation mutation);

    CompletionStage<StateMutationResult> removeMember(RemoveMemberMutation mutation);

    CompletionStage<StateMutationResult> promote(PromoteMemberMutation mutation);

    CompletionStage<StateMutationResult> demote(DemoteMemberMutation mutation);

    CompletionStage<StateMutationResult> setTrusted(SetTrustedMutation mutation);

    CompletionStage<StateMutationResult> assignRank(AssignRankMutation mutation);

    CompletionStage<StateMutationResult> updateClan(UpdateClanMutation mutation);

    CompletionStage<StateMutationResult> updateClans(List<UpdateClanMutation> mutations);

    CompletionStage<StateMutationResult> updatePlayer(UpdatePlayerMutation mutation);
}
