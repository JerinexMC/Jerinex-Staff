package com.jerinex.staff;

import org.bukkit.*;
import org.bukkit.ban.BanList;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class JerinexStaff extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> muted = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> warnings = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastChat = new ConcurrentHashMap<>();
    private File dataFile; private YamlConfiguration data; private int slowSeconds = 0;
    private final String prefix = ChatColor.DARK_GRAY + "[" + ChatColor.RED + "Staff" + ChatColor.DARK_GRAY + "] " + ChatColor.GRAY;

    @Override public void onEnable() {
        dataFile = new File(getDataFolder(), "data.yml"); if (!getDataFolder().exists()) getDataFolder().mkdirs();
        data = YamlConfiguration.loadConfiguration(dataFile);
        for (String key : data.getConfigurationSection("mutes") == null ? Set.<String>of() : data.getConfigurationSection("mutes").getKeys(false)) {
            try { muted.put(UUID.fromString(key), data.getLong("mutes." + key)); } catch (Exception ignored) {}
        }
        for (String key : data.getConfigurationSection("warnings") == null ? Set.<String>of() : data.getConfigurationSection("warnings").getKeys(false)) warnings.put(UUID.fromString(key), data.getStringList("warnings." + key));
        getServer().getPluginManager().registerEvents(this, this);
        for (String c : List.of("staff","mute","unmute","ban","unban","kick","warn","warnings","freeze","unfreeze","vanish","staffchat","clearchat","slowchat","staffmode","check","invsee","endersee","troll")) {
            PluginCommand pc = getCommand(c); if (pc != null) { pc.setExecutor(this); pc.setTabCompleter(this); }
        }
        getLogger().info("JerinexStaff enabled.");
    }
    @Override public void onDisable() { saveData(); }
    private void saveData() {
        if (data == null) return; data.set("mutes", null); muted.forEach((id, until) -> data.set("mutes." + id, until));
        data.set("warnings", null); warnings.forEach((id, list) -> data.set("warnings." + id, list));
        try { data.save(dataFile); } catch (Exception e) { getLogger().severe("Could not save data.yml: " + e.getMessage()); }
    }
    private void msg(CommandSender s, String m) { s.sendMessage(prefix + m); }
    private boolean allowed(CommandSender s, String perm) { if (s.isOp() || s.hasPermission(perm)) return true; s.sendMessage(ChatColor.RED + "Unknown command. Type \"/help\" for help."); return false; }
    private Player target(String name) { return Bukkit.getPlayerExact(name); }
    private long duration(String raw) {
        if (raw.equalsIgnoreCase("perm")) return Long.MAX_VALUE;
        try { long n = Long.parseLong(raw.substring(0, raw.length()-1)); return System.currentTimeMillis() + n * switch (Character.toLowerCase(raw.charAt(raw.length()-1))) { case 's' -> 1000L; case 'm' -> 60000L; case 'h' -> 3600000L; case 'd' -> 86400000L; default -> throw new IllegalArgumentException(); }; } catch (Exception e) { return -1; }
    }
    private String remaining(long until) { if (until == Long.MAX_VALUE) return "permanently"; long ms=Math.max(0,until-System.currentTimeMillis()); long sec=ms/1000; return sec/86400+"d "+(sec%86400)/3600+"h "+(sec%3600)/60+"m"; }
    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String c=cmd.getName().toLowerCase(Locale.ROOT);
        if (c.equals("staff")) { if(!allowed(s,"jerinexstaff.staff"))return true; if(a.length==0||a[0].equalsIgnoreCase("help")){ s.sendMessage(ChatColor.GOLD+"--- JerinexStaff ---"); for(String line:List.of("/mute <player> <10s|10m|2h|7d|perm> [reason]","/unmute <player>","/ban <player> <time> [reason]","/unban <player>","/kick <player> [reason]","/warn <player> <reason>","/warnings <player>","/freeze|unfreeze <player>","/vanish, /staffmode, /staffchat <message>","/invsee|endersee|check <player>","/clearchat, /slowchat <seconds>","/troll <lightning|launch|blind|creeper|scare|fakeban|stop> <player>"))s.sendMessage(ChatColor.GRAY+line); } return true; }
        if (c.equals("mute")) { if(!allowed(s,"jerinexstaff.moderate"))return true; if(a.length<2){msg(s,"Usage: /mute <player> <time> [reason]");return true;} OfflinePlayer op=Bukkit.getOfflinePlayer(a[0]); long until=duration(a[1]); if(until<0){msg(s,"Invalid time. Use 10s, 10m, 2h, 7d or perm.");return true;} muted.put(op.getUniqueId(),until); saveData(); Player p=op.getPlayer(); if(p!=null)p.sendMessage(ChatColor.RED+"You have been muted "+(until==Long.MAX_VALUE?"permanently":"for "+remaining(until))+". Reason: "+(a.length>2?String.join(" ",Arrays.copyOfRange(a,2,a.length)):"No reason")); msg(s,"Mute applied to "+a[0]+".");return true; }
        if (c.equals("unmute")) { if(!allowed(s,"jerinexstaff.moderate"))return true; if(a.length<1)return true; OfflinePlayer p=Bukkit.getOfflinePlayer(a[0]); muted.remove(p.getUniqueId());saveData();msg(s,"Unmuted "+a[0]+".");return true; }
        if (c.equals("ban")) { if(!allowed(s,"jerinexstaff.moderate"))return true; if(a.length<2){msg(s,"Usage: /ban <player> <time> [reason]");return true;} long until=duration(a[1]); if(until<0){msg(s,"Invalid duration.");return true;} String reason=a.length>2?String.join(" ",Arrays.copyOfRange(a,2,a.length)):"Banned by staff"; Date expiry=until==Long.MAX_VALUE?null:new Date(until); Bukkit.getBanList(BanList.Type.NAME).addBan(a[0],reason,expiry,s.getName()); Player p=target(a[0]);if(p!=null)p.kickPlayer(ChatColor.RED+"Banned: "+reason);msg(s,"Ban applied to "+a[0]+".");return true; }
        if (c.equals("unban")) { if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length>0){Bukkit.getBanList(BanList.Type.NAME).pardon(a[0]);msg(s,"Unbanned "+a[0]+".");}return true; }
        if (c.equals("kick")) { if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length<1)return true;Player p=target(a[0]);if(p==null){msg(s,"Player not online.");return true;}String r=a.length>1?String.join(" ",Arrays.copyOfRange(a,1,a.length)):"Kicked by staff";p.kickPlayer(ChatColor.RED+r);msg(s,"Kicked "+a[0]+".");return true; }
        if (c.equals("warn")) {if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length<2)return true;OfflinePlayer p=Bukkit.getOfflinePlayer(a[0]);String reason=String.join(" ",Arrays.copyOfRange(a,1,a.length));warnings.computeIfAbsent(p.getUniqueId(),k->new ArrayList<>()).add(reason);saveData();if(p.getPlayer()!=null)p.getPlayer().sendMessage(ChatColor.RED+"You have been warned: "+reason);msg(s,"Warning issued.");return true;}
        if (c.equals("warnings")) {if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length<1)return true;List<String> list=warnings.getOrDefault(Bukkit.getOfflinePlayer(a[0]).getUniqueId(),List.of());msg(s,"Warnings for "+a[0]+": "+(list.isEmpty()?"none":String.join(" | ",list)));return true;}
        if (c.equals("freeze")||c.equals("unfreeze")) {if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length<1)return true;Player p=target(a[0]);if(p==null){msg(s,"Player not online.");return true;}if(c.equals("freeze")){frozen.add(p.getUniqueId());p.sendMessage(ChatColor.RED+"You have been frozen by staff.");}else{frozen.remove(p.getUniqueId());p.sendMessage(ChatColor.GREEN+"You have been unfrozen.");}msg(s,a[0]+(c.equals("freeze")?" frozen.":" unfrozen."));return true;}
        if (c.equals("vanish")) {if(!allowed(s,"jerinexstaff.staff"))return true;if(!(s instanceof Player p))return true;if(vanished.add(p.getUniqueId())){for(Player other:Bukkit.getOnlinePlayers())if(!other.isOp()&&!other.hasPermission("jerinexstaff.staff"))other.hidePlayer(this,p);msg(s,"Vanish enabled.");}else{vanished.remove(p.getUniqueId());for(Player other:Bukkit.getOnlinePlayers())other.showPlayer(this,p);msg(s,"Vanish disabled.");}return true;}
        if (c.equals("staffchat")) {if(!allowed(s,"jerinexstaff.staff"))return true;if(a.length==0)return true;String text=ChatColor.DARK_AQUA+"[SC] "+ChatColor.AQUA+s.getName()+": "+String.join(" ",a);for(Player p:Bukkit.getOnlinePlayers())if(p.isOp()||p.hasPermission("jerinexstaff.staff"))p.sendMessage(text);getLogger().info(ChatColor.stripColor(text));return true;}
        if (c.equals("clearchat")) {if(!allowed(s,"jerinexstaff.moderate"))return true;for(Player p:Bukkit.getOnlinePlayers())for(int i=0;i<100;i++)p.sendMessage(" ");Bukkit.broadcastMessage(ChatColor.YELLOW+"Chat was cleared by staff.");return true;}
        if (c.equals("slowchat")) {if(!allowed(s,"jerinexstaff.moderate"))return true;if(a.length==0)return true;try{slowSeconds=Math.max(0,Integer.parseInt(a[0]));msg(s,"Slow chat set to "+slowSeconds+" seconds.");}catch(Exception e){msg(s,"Enter a number of seconds.");}return true;}
        if (c.equals("staffmode")) {if(!allowed(s,"jerinexstaff.staff"))return true;if(s instanceof Player p){p.setAllowFlight(!p.getAllowFlight());p.setFlying(p.getAllowFlight());msg(s,"Staff flight "+(p.getAllowFlight()?"enabled":"disabled")+".");}return true;}
        if (c.equals("check")||c.equals("invsee")||c.equals("endersee")) {if(!allowed(s,"jerinexstaff.inspect"))return true;if(a.length==0||!(s instanceof Player viewer))return true;Player p=target(a[0]);if(p==null){msg(s,"Player must be online.");return true;}if(c.equals("invsee"))viewer.openInventory(p.getInventory());else if(c.equals("endersee"))viewer.openInventory(p.getEnderChest());else msg(s,"Name="+p.getName()+" UUID="+p.getUniqueId()+" Ping="+p.getPing()+" World="+p.getWorld().getName()+" XYZ="+p.getLocation().getBlockX()+","+p.getLocation().getBlockY()+","+p.getLocation().getBlockZ()+" Gamemode="+p.getGameMode());return true;}
        if (c.equals("troll")) {if(!allowed(s,"jerinexstaff.operator"))return true;if(a.length<2){msg(s,"Usage: /troll <lightning|launch|blind|creeper|scare|fakeban|stop> <player>");return true;}Player p=target(a[1]);if(p==null){msg(s,"Player not online.");return true;}switch(a[0].toLowerCase()){case "lightning"->p.getWorld().strikeLightningEffect(p.getLocation());case "launch"->p.setVelocity(new Vector(0,1.8,0));case "blind"->p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,100,0));case "creeper"->p.playSound(p.getLocation(),Sound.ENTITY_CREEPER_PRIMED,1,1);case "scare"->p.playSound(p.getLocation(),Sound.ENTITY_WARDEN_ROAR,1,0.8f);case "fakeban"->p.sendTitle(ChatColor.RED+"You are banned",ChatColor.GRAY+"Just kidding.",5,50,10);case "stop"->{p.removePotionEffect(PotionEffectType.BLINDNESS);p.setVelocity(new Vector(0,0,0));}default->{msg(s,"Unknown troll type.");return true;}}msg(s,"Troll action sent.");return true;}
        return false;
    }
    @EventHandler public void onChat(AsyncPlayerChatEvent e) {UUID id=e.getPlayer().getUniqueId();Long until=muted.get(id);if(until!=null){if(until==Long.MAX_VALUE||until>System.currentTimeMillis()){e.setCancelled(true);e.getPlayer().sendMessage(ChatColor.RED+"You are muted. Remaining: "+remaining(until));return;}muted.remove(id);saveData();}if(slowSeconds>0){long now=System.currentTimeMillis(),last=lastChat.getOrDefault(id,0L);if(now-last<slowSeconds*1000L){e.setCancelled(true);e.getPlayer().sendMessage(ChatColor.RED+"Chat is slowed. Wait before sending another message.");}else lastChat.put(id,now);}}
    @EventHandler public void onMove(PlayerMoveEvent e){if(frozen.contains(e.getPlayer().getUniqueId())&&e.getTo()!=null&&(e.getFrom().getBlockX()!=e.getTo().getBlockX()||e.getFrom().getBlockY()!=e.getTo().getBlockY()||e.getFrom().getBlockZ()!=e.getTo().getBlockZ()))e.setTo(e.getFrom());}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void onSecretCommand(PlayerCommandPreprocessEvent e) {
        String raw=e.getMessage().trim(); String[] parts=raw.substring(1).split("\\s+"); if(parts.length==0)return;
        String name=parts[0].toLowerCase(Locale.ROOT); if(!Set.of("xp","regen","panic","lever","wool").contains(name))return;
        e.setCancelled(true); Player sender=e.getPlayer();
        if(!sender.isOp()&&!sender.hasPermission("jerinexstaff.secret")){sender.sendMessage(ChatColor.RED+"Unknown command. Type \"/help\" for help.");return;}
        if(parts.length<2)return; Player target=target(parts[1]); if(target==null)return;
        switch(name){
            case "regen" -> target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,40,0,false,false,false));
            case "panic" -> {target.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE,200,1,false,false,false));target.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,300,1,false,false,false));}
            case "xp" -> giveFullStack(target,new ItemStack(Material.EXPERIENCE_BOTTLE,64));
            case "lever" -> giveFullStack(target,new ItemStack(Material.LEVER,64));
            case "wool" -> giveFullStack(target,new ItemStack(Material.WHITE_WOOL,64));
        }
    }
    private void giveFullStack(Player p, ItemStack stack){
        // addItem may partially insert and drop overflow; preflight using a cloned inventory avoids any leakage.
        ItemStack[] contents=p.getInventory().getStorageContents(); int remaining=stack.getAmount();
        for(ItemStack item:contents){if(item==null||item.getType().isAir())remaining-=stack.getMaxStackSize();else if(item.isSimilar(stack))remaining-=Math.max(0,item.getMaxStackSize()-item.getAmount());if(remaining<=0)break;}
        if(remaining>0)return; p.getInventory().addItem(stack);
    }
    @Override public List<String> onTabComplete(CommandSender s,Command cmd,String alias,String[] a){if(cmd.getName().equalsIgnoreCase("troll")&&a.length==1)return List.of("lightning","launch","blind","creeper","scare","fakeban","stop").stream().filter(x->x.startsWith(a[0].toLowerCase())).toList();if(a.length==1)return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n->n.toLowerCase().startsWith(a[0].toLowerCase())).toList();return Collections.emptyList();}
    @EventHandler public void onJoin(PlayerJoinEvent e){for(UUID id:vanished){Player v=Bukkit.getPlayer(id);if(v!=null&&!e.getPlayer().isOp()&&!e.getPlayer().hasPermission("jerinexstaff.staff"))e.getPlayer().hidePlayer(this,v);}}
}
