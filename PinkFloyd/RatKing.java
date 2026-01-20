package PinkFloyd;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class RatKing extends Robot {

    public RatKing(RobotController rc) throws GameActionException {
        super(rc);
    }

    void play() throws GameActionException {
//        System.out.println("Starting slot index: " + currentSlotMapping);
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
            Direction dir = closestEnemy != null ? rc.getLocation().directionTo(closestEnemy) : rc.getLocation().directionTo(center);
            if (dir == Direction.CENTER) dir = rc.getDirection();
            for (int i=7; i>=0; i--) {
                if (rc.canBuildRat(rc.getLocation().add(dir).add(dir))) {
                    rc.buildRat(rc.getLocation().add(dir).add(dir));
                    break;
                }

                dir = dir.rotateRight();
            }
        }

        Direction moveDir;
        if (Cache.enemyCacheSize > 0 || Robot.closeCat != null)
            moveDir = Navigation.ratKingDirEval();
        else if ((rc.getRoundNum() / 4) % 10 != 0)
            moveDir = Navigation.ratKingDirEval(); // pass
        else if (TargetManager.towersSeen > 0)
            moveDir = Navigation.navigate(TargetManager.closestCheeseTower(rc.getLocation()));
        else
            moveDir = Navigation.navigate(center);

        MovementManager.move(moveDir);
        MicroManager.tryBlockCat(true);

        MapLocation closestEnemy = Cache.closestEnemy();
        if (rc.canAttack(closestEnemy)) rc.attack(closestEnemy);
    }

    void initTurn() throws GameActionException {
        super.initTurn();
    }

    void endTurn() throws GameActionException {
        rc.writeSharedArray(2, Util.encodePosition(rc.getLocation()));

        super.endTurn();

        Comms.readSqueaks();

        Comms.updateSharedMines();
        Comms.updateSharedWalls();

        Comms.endTurn();
    }
}