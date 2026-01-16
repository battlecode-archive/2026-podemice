package KatyPerry;

import battlecode.common.*;

public class RatKing extends Robot {
    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
        int bonusSpawn = 0;
        if (Cache.enemyCacheSize > 0 && (
                Cache.allyCacheSize - Cache.enemyCacheSize < 2
                || Cache.enemyCacheSize == Cache.MAX_ENEMY_CACHE_SIZE)
        ) bonusSpawn += 20;

        if (rc.getGlobalCheese() > 2500) {
            bonusSpawn += rc.getGlobalCheese() / (Math.max(rc.getCurrentRatCost(), 50) - 40);
        }

        if (rc.getCurrentRatCost() < 40 + bonusSpawn) {
            MapLocation closestEnemy = Cache.closestEnemy();
            Direction dir = closestEnemy != null ? rc.getLocation().directionTo(closestEnemy) : rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        Direction away = ((lastSeenCat == null || rc.getRoundNum() - catTurn > 3) ? center : lastSeenCat.location).directionTo(rc.getLocation());
        Direction moveDir = Navigation.navigate(Util.addMultipleDir(rc.getLocation(), away, 10));

        if (rc.onTheMap(Util.addMultipleDir(rc.getLocation(), away, 10)))
            rc.setIndicatorDot(Util.addMultipleDir(rc.getLocation(), away, 10), 0, 255, 255);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat();

        MapLocation closestEnemy = Cache.closestEnemy();
        if (rc.canAttack(closestEnemy)) rc.attack(closestEnemy);
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(0, Util.encodePosition(rc.getLocation()));
    }
}
