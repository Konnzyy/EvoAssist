package com.konzy.evo_assist.client.features.rewards;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Files;
import static com.konzy.evo_assist.client.features.rewards.RewardMessageParser.Type.*;

public final class RewardStatisticsChecks {
    private static int checks;
    private static void check(boolean success, String message) {
        checks++;
        if (!success) throw new AssertionError(message);
    }
    private static void parsed(String text, RewardMessageParser.Type type, String amount) {
        var reward = RewardMessageParser.parse(text).orElseThrow();
        check(reward.type() == type && reward.amount().compareTo(new BigDecimal(amount)) == 0, text);
    }
    public static void main(String[] args) throws Exception {
        parsed("§7+ 3.64B(84% бонус)", MONEY, "3640000000");
        parsed("+ 48 \uE365", SHARDS, "48");
        parsed("+ 1 жетон", TOKENS, "1");
        parsed("+ 2 жетона", TOKENS, "2");
        parsed("+ 3 жетонов", TOKENS, "3");
        parsed("+ 1 адский жетон", INFERNAL_TOKENS, "1");
        parsed("+ 3 адских жетона", INFERNAL_TOKENS, "3");
        parsed("+ 4 адских жетонов", INFERNAL_TOKENS, "4");
        parsed("+ 1 энд жетон", END_TOKENS, "1");
        parsed("+ 2 энд жетона", END_TOKENS, "2");
        parsed("+ 1 эндер жетон", END_TOKENS, "1");
        parsed("§7+ §d4 эндер жетона", END_TOKENS, "4");
        parsed("+ 5 эндер жетонов", END_TOKENS, "5");
        parsed("+ 5 энд жетонов", END_TOKENS, "5");
        parsed("+ 38 очков клана", CLAN_POINTS, "38");
        parsed("+ 4 опыта клана", CLAN_EXPERIENCE, "4");
        parsed("+ 5 золота клана(37% Бонус)", CLAN_GOLD, "5");
        parsed("6 золота клана", CLAN_GOLD, "6");
        parsed("3 опыта клана", CLAN_EXPERIENCE, "3");
        parsed("+ 2.15M", MONEY, "2150000");
        parsed("+ 4.43T", MONEY, "4430000000000");
        parsed("+ 5.23Q", MONEY, "5230000000000000");
        parsed("+ 1K", MONEY, "1000");
        parsed("+ 250", MONEY, "250");
        parsed("+\u00a01\u202f234 очка клана", CLAN_POINTS, "1234");
        parsed("+ 2,15M", MONEY, "2150000");
        parsed("+ 130.28B(36% bonus)", MONEY, "130280000000");
        parsed("+ 30.1B(36% bonus)", MONEY, "30100000000");
        parsed("+ 121\uE365", SHARDS, "121");
        parsed("+ 1 token", TOKENS, "1");
        parsed("+ 3 tokens", TOKENS, "3");
        parsed("+ 1 nether token", INFERNAL_TOKENS, "1");
        parsed("+ 5 nether tokens", INFERNAL_TOKENS, "5");
        parsed("+ 1 ender token", END_TOKENS, "1");
        parsed("+ 5 ender tokens", END_TOKENS, "5");
        parsed("+ Clan 90 points", CLAN_POINTS, "90");
        parsed("+ Clan 1 point", CLAN_POINTS, "1");
        parsed("+ Clan 11 XP", CLAN_EXPERIENCE, "11");
        parsed("+ Clan 0 XP", CLAN_EXPERIENCE, "0");
        parsed("+ Clan 6 Gold (15% bonus)", CLAN_GOLD, "6");
        parsed("6 Clan Gold", CLAN_GOLD, "6");
        parsed("3 Clan XP", CLAN_EXPERIENCE, "3");
        parsed("+ 3 Clan points", CLAN_POINTS, "3");
        for (String text : new String[]{"+4 Cursed Tokens", "+3 Catacombs Dungeon XP", "+ Rune Case",
                "[Clan] Player: + 5 ender tokens", "Player: + Clan 90 points", "5 nether tokens",
                "+ 1.5 ender tokens", "+ Clan 5K points", "+ Clan 5", "+ 5 clan tokens",
                "You killed player Player and gained $111.15K"})
            check(RewardMessageParser.parse(text).isEmpty(), "Reject EU unrelated reward: " + text);
        for (String text : new String[]{"Игрок: + 3.64B", "+ 1 меч", "- 5 золота клана", "6 очков клана", "250",
                "+ 1.5 жетона", "+ 5K очков клана", "Награды за босса", "+ 5 опыта персонажа",
                "+ 1 алмазный жетон", "1 адский жетон"}) {
            check(RewardMessageParser.parse(text).isEmpty(), "Reject " + text);
        }
        check(RewardMessageParser.compactMoney(new BigDecimal("5230000000000000")).equals("5.23Q"), "Q formatting");
        check(RewardMessageParser.compactMoney(new BigDecimal("2150000")).equals("2.15M"), "two decimals");
        check(RewardMessageParser.compactMoney(new BigDecimal("1000")).equals("1.00K"), "two trailing decimals");
        check(RewardMessageParser.compactMoney(new BigDecimal("999999")).equals("1.00M"), "rounded boundary");
        Path directory = Files.createDirectories(Path.of(args[0]));
        Path file = Files.createTempFile(directory, "reward-check-", ".properties");
        var stats = new RewardStatistics(file, error -> { throw new AssertionError(error); });
        check(!stats.hasBossStatistics() && !stats.hasClanStatistics(), "No reset data without a server");
        stats.connect("PLAY.EXAMPLE.COM:25565");
        check(!stats.hasBossStatistics() && !stats.hasClanStatistics(), "Empty server has no reset data");
        stats.receive("+ 3.64B(84% бонус)\n+ 48 \uE365\n+ 1 жетон\n+ 3 адских жетона\n+ 5 энд жетонов\n+ 38 очков клана\n+ 4 опыта клана\n+ 5 золота клана(37% бонус)");
        check(stats.current().money.compareTo(new BigDecimal("3640000000")) == 0
                && stats.current().shards == 48 && stats.current().tokens == 1
                && stats.current().infernalTokens == 3 && stats.current().endTokens == 5
                && stats.current().clanPoints == 38 && stats.current().clanExperience == 4
                && stats.current().clanGold == 5, "full screenshot batch");
        stats.receive("6 золота клана\n3 опыта клана");
        check(stats.current().clanGold == 11 && stats.current().clanExperience == 7,
                "Separate clan rewards without plus are accumulated");
        check(stats.hasBossRewardStatistics() && stats.hasBossTokenStatistics() && stats.hasClanStatistics(), "Rewards enable each reset");
        stats.disconnect();
        stats.receive("+ 100Q");
        stats = new RewardStatistics(file, error -> { throw new AssertionError(error); });
        check(stats.current().money.compareTo(new BigDecimal("3640000000")) == 0
                && stats.current().infernalTokens == 3 && stats.current().endTokens == 5,
                "saved on restart, disconnected messages ignored");
        stats.connect("other.example.com");
        check(!stats.hasBossStatistics() && !stats.hasClanStatistics(), "Reset availability follows selected server");
        check(stats.current().tokens == 0 && stats.current().infernalTokens == 0
                && stats.current().endTokens == 0 && stats.current().clanPoints == 0, "separate server");
        stats.receive("+ 2 жетона\n+ 4 адских жетона\n+ 5 энд жетонов");
        check(!stats.hasBossRewardStatistics() && stats.hasBossTokenStatistics() && !stats.hasClanStatistics(),
                "Tokens alone enable only token reset");
        stats.connect("play.example.com");
        check(stats.current().tokens == 1 && stats.current().infernalTokens == 3
                && stats.current().endTokens == 5 && stats.current().clanGold == 11,
                "restore original server and default port normalization");
        stats.resetBossRewards();
        check(!stats.hasBossRewardStatistics() && stats.hasBossTokenStatistics(), "Reward reset preserves tokens");
        check(stats.current().money.signum() == 0 && stats.current().shards == 0
                && stats.current().tokens == 1 && stats.current().infernalTokens == 3,
                "independent boss reward reset");
        stats.resetBossTokens();
        check(!stats.hasBossStatistics() && stats.hasClanStatistics(), "Token reset disables only its own button");
        check(stats.current().money.signum() == 0 && stats.current().shards == 0
                && stats.current().tokens == 0 && stats.current().infernalTokens == 0
                && stats.current().endTokens == 0 && stats.current().clanPoints == 38, "independent token reset");
        stats.receive("+ 1K");
        stats.resetClan();
        stats = new RewardStatistics(file, error -> { throw new AssertionError(error); });
        check(stats.current().clanPoints == 0 && stats.current().clanExperience == 0
                && stats.current().clanGold == 0 && stats.current().money.compareTo(new BigDecimal("1000")) == 0, "independent clan reset persists");
        check(stats.hasBossStatistics() && !stats.hasClanStatistics(), "Reset availability restored from saved data");
        stats.connect("other.example.com");
        check(stats.current().tokens == 2 && stats.current().infernalTokens == 4
                && stats.current().endTokens == 5, "other server survives resets");
        stats.connect("neo.diamondworld.gg");
        stats.receive("Your reward for eliminating Hydra boss (33107\uE35E):\n+ 130.28B(36% bonus)\n+ 121\uE365\n+ 3 tokens\n+ Clan 90 points\n+ Clan 11 XP\n+ Rune Case");
        stats.receive("Your reward for eliminating Cyclops boss (1049\uE35E):\n+ 78.83B(36% bonus)\n+ 66\uE365\n+ 1 token\n+ Clan 52 points\n+ Clan 6 XP\n+ Clan 6 Gold (15% bonus)");
        stats.receive("+ 5 nether tokens\n+ 5 ender tokens\n6 Clan Gold\n3 Clan XP\nPrayer successful");
        check(stats.current().money.compareTo(new BigDecimal("209110000000")) == 0
                && stats.current().shards == 187 && stats.current().tokens == 4
                && stats.current().infernalTokens == 5 && stats.current().endTokens == 5
                && stats.current().clanPoints == 142 && stats.current().clanExperience == 20
                && stats.current().clanGold == 12, "EU reward batches and separate clan payouts");
        stats.receive("You killed player Player and gained $111.15K");
        check(stats.current().kills == 1 && stats.current().money.compareTo(new BigDecimal("209110000000")) == 0,
                "EU kill confirmations do not credit boss money");
        stats = new RewardStatistics(file, error -> { throw new AssertionError(error); });
        stats.connect("neo.diamondworld.gg");
        check(stats.current().tokens == 4 && stats.current().clanGold == 12 && stats.current().kills == 1,
                "EU statistics persist across restart");
        stats.connect("play.example.com");
        check(stats.current().tokens == 0 && stats.current().kills == 0,
                "EU statistics do not change the original server");
        Files.delete(file);
        System.out.println("Reward statistics checks passed: " + checks);
    }
}
