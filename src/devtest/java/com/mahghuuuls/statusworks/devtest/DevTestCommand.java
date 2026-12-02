package com.mahghuuuls.statusworks.devtest;

import com.mahghuuuls.statusworks.api.StackChange;
import com.mahghuuuls.statusworks.api.StatusService;
import com.mahghuuuls.statusworks.api.StatusworksApi;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.function.Consumer;

/**
 * {@code /stwdev} checks for the development runtime:
 * <ul>
 *   <li>{@code dead}: applies a status to a zombie that has just died; must fail.</li>
 *   <li>{@code nonliving}: applies a status to a dropped item; must fail.</li>
 *   <li>{@code fakeplayer}: applies a status to Forge's fake player; must fail.</li>
 *   <li>{@code unknown}: uses an unknown id 100 times; the server log must warn once.</li>
 *   <li>{@code spawn <n>}: summons n named zombies without AI around the sender.</li>
 *   <li>{@code bulk <duration>}: applies the shared test status with that duration to every zombie named
 *   {@code stwbulk} within 64 blocks.</li>
 *   <li>{@code bulkpool}: gives the draining speed pool to every zombie named {@code stwbulk} within 64 blocks.</li>
 *   <li>{@code bulkmark}: the sender marks every zombie named {@code stwbulk} within 64 blocks with the unlimited
 *   test mark.</li>
 *   <li>{@code load}: builds the REQ-193 budget load ({@link DevTestLoad}) at the sender, or at the world spawn from
 *   the console; {@code load count} counts it, and {@code load clear} removes it.</li>
 *   <li>{@code group <type> <ok|throw|refuse> [times]}: how the type's next invalidations answer; {@code group read}
 *   reads the five group types on the sender, {@code group readold} on the player object the last clone replaced.</li>
 *   <li>{@code settled <add|throw|off>}: the next {@code grouped} settled signal adds a stack or throws, once.</li>
 *   <li>{@code mana <reset|accept|arm>}, {@code loop <on|off|starttick>}, {@code canceljoin [mob]},
 *   {@code deepchain}: the mana model, the runaway loop (also started at the next tick start), a canceled next join,
 *   and the 9-deep callback chain.</li>
 *   <li>{@code loop count <n> [clearmana] [arm]}: a loop on the sender for n loop notices, started now; with
 *   {@code clearmana} the n-th notice withdraws {@code manacurse} instead (n = 8: the withdrawal runs in a pass
 *   deferred by the pass limit); with {@code arm}, the mana model is armed first. {@code loop peer <mob> [n]}: the
 *   sender and the named mob (its name must start with {@code stwloop}) loop for n notices each (default 12),
 *   started now, and each loop notice reads the other's {@code loop} group. {@code loop off} stops every loop.</li>
 *   <li>{@code snapshot [self|<entity>]}: logs the status snapshot of the target through the public API, one line
 *   per row; {@code snapshot keep [<entity>]} also keeps it and {@code snapshot kept} logs the kept one again;
 *   {@code snapshot hold [<entity>]} holds the entity object and {@code snapshot held} snapshots that object again
 *   (after it died, unloaded or was replaced).</li>
 *   <li>{@code watch <ticks> [mob]}: logs every group's availability on the sender (and the named mob) at each
 *   server tick start, in the sender's own tick, and at each tick end, for that many ticks.</li>
 * </ul>
 */
final class DevTestCommand extends CommandBase {

    @Override
    public String getName() {
        return "stwdev";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/stwdev <dead|nonliving|fakeplayer|unknown|spawn <n>|bulk <duration>|bulkpool|bulkmark"
                + "|load [clear|count]|group <type> <ok|throw|refuse> [times]|group read|group readold"
                + "|settled <add|throw|off>|mana <reset|accept|arm>|loop <on|off|starttick>"
                + "|loop count <n> [clearmana] [arm]|loop peer <stwloop mob> [n]|watch <ticks> [mob]|canceljoin [mob]"
                + "|snapshot [self|<entity>|keep [<entity>]|kept|hold [<entity>]|held]|potiondetail throw <on|off>"
                + "|deepchain>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 1) {
            throw new WrongUsageException(getUsage(sender));
        }
        World world = sender.getEntityWorld();
        BlockPos pos = sender.getPosition();
        StatusService statuses = StatusworksApi.statuses();
        String shared = DevTestMod.id("shared");
        switch (args[0]) {
            case "dead": {
                EntityZombie zombie = zombie(world, pos, "stwdead");
                world.spawnEntity(zombie);
                zombie.setHealth(0.0F);
                StackChange r = statuses.apply(zombie, shared, 1);
                log(sender, "dead apply result: " + r + " alive=" + zombie.isEntityAlive());
                zombie.setDead();
                break;
            }
            case "nonliving": {
                EntityItem item = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                        new ItemStack(Items.STICK));
                world.spawnEntity(item);
                StackChange r = statuses.apply(item, shared, 1);
                log(sender, "nonliving apply result: " + r);
                item.setDead();
                break;
            }
            case "fakeplayer": {
                FakePlayer fake = FakePlayerFactory.getMinecraft((WorldServer) world);
                StackChange r = statuses.apply(fake, shared, 1);
                log(sender, "fakeplayer apply result: " + r + " has=" + statuses.has(fake, shared));
                break;
            }
            case "unknown": {
                Entity self = sender.getCommandSenderEntity();
                if (self == null) {
                    throw new CommandException("run this as a player");
                }
                StackChange last = null;
                for (int i = 0; i < 100; i++) {
                    last = statuses.apply(self, DevTestMod.id("no_such_status"), 1);
                }
                log(sender, "unknown id called 100 times; last result: " + last);
                break;
            }
            case "spawn": {
                int n = args.length > 1 ? parseInt(args[1], 1, 1000) : 1;
                for (int i = 0; i < n; i++) {
                    BlockPos p = pos.add((i % 20) * 2 - 20, 0, (i / 20) * 2 + 3);
                    world.spawnEntity(zombie(world, p, "stwbulk"));
                }
                log(sender, "spawned " + n + " zombies named stwbulk");
                break;
            }
            case "bulk": {
                int duration = args.length > 1 ? parseInt(args[1], 1) : 20;
                int applied = 0;
                for (EntityZombie z : world.getEntitiesWithinAABB(EntityZombie.class,
                        new net.minecraft.util.math.AxisAlignedBB(pos).grow(64))) {
                    if ("stwbulk".equals(z.getCustomNameTag())
                            && statuses.apply(z, shared, 1, null, duration).succeeded()) {
                        applied++;
                    }
                }
                log(sender, "bulk applied " + shared + " for " + duration + " ticks to " + applied + " zombies");
                break;
            }
            case "bulkpool": {
                String pool = DevTestMod.id("pspeed");
                int created = 0;
                for (EntityZombie z : world.getEntitiesWithinAABB(EntityZombie.class,
                        new net.minecraft.util.math.AxisAlignedBB(pos).grow(64))) {
                    if ("stwbulk".equals(z.getCustomNameTag())
                            && StatusworksApi.pools().add(z, pool, 0).succeeded()) {
                        created++;
                    }
                }
                log(sender, "bulkpool gave " + pool + " to " + created + " zombies");
                break;
            }
            case "bulkmark": {
                String mark = DevTestMod.id("mnone");
                Entity source = sender.getCommandSenderEntity();
                int created = 0;
                for (EntityZombie z : world.getEntitiesWithinAABB(EntityZombie.class,
                        new net.minecraft.util.math.AxisAlignedBB(pos).grow(64))) {
                    if ("stwbulk".equals(z.getCustomNameTag())
                            && StatusworksApi.marks().mark(source, z, mark).succeeded()) {
                        created++;
                    }
                }
                log(sender, "bulkmark marked " + created + " zombies with " + mark);
                break;
            }
            case "load": {
                Consumer<String> out = line -> log(sender, line);
                if (args.length > 1 && "clear".equals(args[1])) {
                    DevTestLoad.clear((WorldServer) world, out);
                } else if (args.length > 1 && "count".equals(args[1])) {
                    DevTestLoad.count((WorldServer) world, out);
                } else if (args.length > 1) {
                    throw new WrongUsageException(getUsage(sender));
                } else {
                    Entity self = sender.getCommandSenderEntity();
                    DevTestLoad.build((WorldServer) world, self != null ? pos : world.getSpawnPoint(), out);
                }
                break;
            }
            case "group": {
                EntityPlayer player = getCommandSenderAsPlayer(sender);
                if (args.length >= 2 && ("read".equals(args[1]) || "readold".equals(args[1]))) {
                    boolean old = "readold".equals(args[1]);
                    EntityPlayer target = old ? GroupTestTypes.lastReplaced : player;
                    if (target == null) {
                        throw new CommandException("no player object was replaced yet");
                    }
                    for (String name : GroupTestTypes.NAMES) {
                        log(sender, (old ? "group_read_old" : "group_read") + " type=" + name + " obj="
                                + GroupTestTypes.obj(target) + " " + StatusworksApi.contributions()
                                .group(target, DevTestMod.id(name)));
                    }
                    log(sender, "group_switches " + GroupTestTypes.switches());
                    break;
                }
                if (args.length < 3) {
                    throw new WrongUsageException(getUsage(sender));
                }
                GroupTestTypes.Behavior b = GroupTestTypes.BEHAVIOR.get(DevTestMod.id(args[1]));
                if (b == null || !java.util.Arrays.asList("ok", "throw", "refuse").contains(args[2])) {
                    throw new WrongUsageException(getUsage(sender));
                }
                int times = args.length > 3 ? parseInt(args[3], 1) : -1;
                b.mode = args[2];
                b.times = times;
                log(sender, "group_behavior type=" + args[1] + " mode=" + b.mode + " times=" + b.times);
                break;
            }
            case "mana": {
                EntityPlayer player = getCommandSenderAsPlayer(sender);
                if (args.length >= 2 && "reset".equals(args[1])) {
                    GroupTestTypes.manaSaved = 110;
                    GroupTestTypes.manaAccepted = null;
                    GroupTestTypes.manaArmedFor = null;
                    GroupTestTypes.manaLastRefusal = null;
                    log(sender, "mana_reset saved=110 base_max=120");
                } else if (args.length >= 2 && "arm".equals(args[1])) {
                    GroupTestTypes.manaArmedFor = player;
                    log(sender, "mana_armed: tries its first acceptance every tick and at every settled signal");
                } else if (args.length >= 2 && "accept".equals(args[1])) {
                    log(sender, GroupTestTypes.tryAcceptMana(player));
                } else {
                    throw new WrongUsageException(getUsage(sender));
                }
                break;
            }
            case "loop": {
                if (args.length >= 3 && "count".equals(args[1])) {
                    EntityPlayer player = getCommandSenderAsPlayer(sender);
                    int n = parseInt(args[2], 1);
                    java.util.List<String> opts = java.util.Arrays.asList(args).subList(3, args.length);
                    GroupTestTypes.LOOP_BUDGET.put(player, n);
                    GroupTestTypes.loopClearManaFor = opts.contains("clearmana") ? player : null;
                    if (opts.contains("arm")) {
                        GroupTestTypes.manaArmedFor = player;
                    }
                    log(sender, "loop count " + n + " clearmana=" + opts.contains("clearmana") + " arm="
                            + opts.contains("arm") + " tick=" + GroupTestTypes.tick());
                    statuses.apply(player, DevTestMod.id("loopstatus"), 1);
                    log(sender, "loop count started; budget_left=" + GroupTestTypes.LOOP_BUDGET.get(player)
                            + " tick=" + GroupTestTypes.tick());
                    break;
                }
                if (args.length >= 3 && "peer".equals(args[1])) {
                    EntityPlayer player = getCommandSenderAsPlayer(sender);
                    net.minecraft.entity.EntityLivingBase mob = GroupTestTypes.named(world, args[2]);
                    if (mob == null) {
                        throw new CommandException("no loaded mob named " + args[2]);
                    }
                    if (!args[2].startsWith("stwloop")) {
                        throw new CommandException("the loop type applies only to mobs named stwloop...");
                    }
                    int n = args.length > 3 ? parseInt(args[3], 1) : 12;
                    GroupTestTypes.LOOP_BUDGET.put(player, n);
                    GroupTestTypes.LOOP_BUDGET.put(mob, n);
                    GroupTestTypes.peerA = player;
                    GroupTestTypes.peerB = mob;
                    log(sender, "loop peer " + args[2] + " n=" + n + " tick=" + GroupTestTypes.tick());
                    statuses.apply(player, DevTestMod.id("loopstatus"), 1);
                    statuses.apply(mob, DevTestMod.id("loopstatus"), 1);
                    log(sender, "loop peer started tick=" + GroupTestTypes.tick());
                    break;
                }
                if (args.length < 2 || !java.util.Arrays.asList("on", "off", "starttick").contains(args[1])) {
                    throw new WrongUsageException(getUsage(sender));
                }
                if ("off".equals(args[1])) {
                    GroupTestTypes.loopsOff();
                    log(sender, "loop off: every loop stopped");
                    break;
                }
                if ("starttick".equals(args[1])) {
                    GroupTestTypes.loopOn = true;
                    GroupTestTypes.loopAtTickStart = getCommandSenderAsPlayer(sender);
                    log(sender, "loop starttick: on, loopstatus applied at the next tick start");
                    break;
                }
                GroupTestTypes.loopOn = "on".equals(args[1]);
                log(sender, "loop " + args[1]);
                break;
            }
            case "settled": {
                if (args.length < 2 || !java.util.Arrays.asList("add", "throw", "off").contains(args[1])) {
                    throw new WrongUsageException(getUsage(sender));
                }
                GroupTestTypes.settledAddArmed = "add".equals(args[1]);
                GroupTestTypes.settledThrowArmed = "throw".equals(args[1]);
                log(sender, "settled " + args[1] + ": " + GroupTestTypes.switches());
                break;
            }
            case "watch": {
                if (args.length < 2) {
                    throw new WrongUsageException(getUsage(sender));
                }
                EntityPlayer player = getCommandSenderAsPlayer(sender);
                net.minecraft.entity.EntityLivingBase mob = null;
                if (args.length > 2) {
                    mob = GroupTestTypes.named(world, args[2]);
                    if (mob == null) {
                        throw new CommandException("no loaded mob named " + args[2]);
                    }
                }
                GroupTestTypes.watchPlayer = player;
                GroupTestTypes.watchMob = mob;
                GroupTestTypes.watchTicks = parseInt(args[1], 1);
                log(sender, "watch ticks=" + GroupTestTypes.watchTicks + " mob=" + (mob == null ? "none"
                        : mob.getName()) + " tick=" + GroupTestTypes.tick());
                break;
            }
            case "potiondetail": {
                // /stwdev potiondetail throw on|off: the test throwing potion detail provider (single player)
                if (args.length != 3 || !"throw".equals(args[1])
                        || !("on".equals(args[2]) || "off".equals(args[2]))) {
                    throw new WrongUsageException("/stwdev potiondetail throw <on|off>");
                }
                PotionDetailProbe.setThrowing("on".equals(args[2]));
                log(sender, "potiondetail throw " + args[2]);
                break;
            }
            case "snapshot": {
                // /stwdev snapshot [self|<entity>] | keep [<entity>] | kept | hold [<entity>] | held
                String sub = args.length > 1 ? args[1] : "self";
                if ("kept".equals(sub)) {
                    if (SnapshotProbe.kept == null) {
                        throw new CommandException("no snapshot was kept");
                    }
                    SnapshotProbe.log("kept", SnapshotProbe.keptLabel, SnapshotProbe.kept);
                    log(sender, "snapshot kept logged");
                    break;
                }
                if ("held".equals(sub)) {
                    if (SnapshotProbe.held == null) {
                        throw new CommandException("no entity object is held");
                    }
                    Entity h = SnapshotProbe.held;
                    DevTestMod.LOGGER.info("[stw-devtest] snapshot held entity={} {}", SnapshotProbe.label(h),
                            SnapshotProbe.heldState(h));
                    SnapshotProbe.log("held", SnapshotProbe.label(h), SnapshotProbe.take(h));
                    log(sender, "snapshot held logged");
                    break;
                }
                boolean keep = "keep".equals(sub);
                boolean hold = "hold".equals(sub);
                String targetArg = keep || hold ? (args.length > 2 ? args[2] : "self") : sub;
                Entity target = "self".equals(targetArg) ? getCommandSenderAsPlayer(sender)
                        : getEntity(server, sender, targetArg);
                com.mahghuuuls.statusworks.api.StatusSnapshot snap = SnapshotProbe.take(target);
                String label = SnapshotProbe.label(target);
                if (keep) {
                    SnapshotProbe.kept = snap;
                    SnapshotProbe.keptLabel = label;
                }
                if (hold) {
                    SnapshotProbe.held = target;
                }
                SnapshotProbe.log(keep ? "keep" : hold ? "hold" : "now", label, snap);
                log(sender, "snapshot " + sub + " " + label + " rows=" + snap.entries().size());
                break;
            }
            case "canceljoin": {
                if (args.length > 1 && "mob".equals(args[1])) {
                    GroupTestTypes.cancelNextMobJoin = true;
                    log(sender, "canceljoin armed: the next mob join is canceled");
                } else {
                    GroupTestTypes.cancelNextJoin = true;
                    log(sender, "canceljoin armed: the next player join is canceled");
                }
                break;
            }
            case "deepchain": {
                EntityPlayer player = getCommandSenderAsPlayer(sender);
                statuses.clear(player, DevTestMod.id("deepchain"));
                statuses.apply(player, DevTestMod.id("deepchain"), 1);
                log(sender, "deepchain started; count=" + statuses.count(player, DevTestMod.id("deepchain")));
                break;
            }
            default:
                throw new WrongUsageException(getUsage(sender));
        }
    }

    private static EntityZombie zombie(World world, BlockPos pos, String name) {
        EntityZombie zombie = new EntityZombie(world);
        zombie.setLocationAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        zombie.setCustomNameTag(name);
        zombie.setNoAI(true);
        zombie.enablePersistence();
        return zombie;
    }

    private static void log(ICommandSender sender, String line) {
        sender.sendMessage(new net.minecraft.util.text.TextComponentString(line));
        DevTestMod.LOGGER.info("[stw-devtest] {}", line);
    }
}
