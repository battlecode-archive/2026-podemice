package ZaraLarsson;

import battlecode.common.*;

public class MicroManager {
    static RobotController rc;

    static void init(RobotController rc) {
        MicroManager.rc = rc;
    }

    static void attackPlusBait(MapLocation roundTarget) throws GameActionException {
        rc.attack(roundTarget);

        Direction away = roundTarget.directionTo(rc.getLocation());
        if (rc.canMove(away)) rc.move(away);
        else if (rc.canMove(away.rotateLeft())) rc.move(away.rotateLeft());
        else if (rc.canMove(away.rotateRight())) rc.move(away.rotateRight());
    }

    static void tryAttackTrap() throws GameActionException {
        MapLocation roundTarget = Robot.roundTarget;
        MapLocation loc = rc.getLocation();

        if (!rc.canSenseLocation(roundTarget)) {
            if (rc.canTurn()) rc.turn(loc.directionTo(roundTarget));
            else return;
        }

        if (rc.canAttack(roundTarget)) {
            attackPlusBait(roundTarget);

            return;
        }

        if (rc.canAttack(loc.add(rc.getDirection()))) {
            attackPlusBait(loc.add(rc.getDirection()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateLeft()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateLeft()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateRight()))) {
            attackPlusBait(loc.add(rc.getDirection().rotateRight()));
        }

        if ((Robot.rc.getRawCheese() < 20 && rc.getGlobalCheese() < 500) || Robot.rc.getRoundNum() - Robot.placeTrapTurn <= 2
                || Cache.enemyCacheSize+1 <= Cache.allyCacheSize)
            return;

        RobotInfo[] nearEnemies = Cache.enemyCache;
        for (int i = nearEnemies.length-1; i>=0; i--) {
            RobotInfo info = nearEnemies[i];
            if (info == null || info.getHealth() < rc.getHealth()) continue;

            Direction dir = Robot.rc.getLocation().directionTo(info.location);
            for (int j=7; j>=0; j--) {
                if (Robot.rc.canPlaceRatTrap(info.location.add(dir))) {
                    Robot.rc.placeRatTrap(info.location.add(dir));
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    return;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryAttackCat() throws GameActionException {
        RobotInfo cat = Robot.closeCat;
        MapLocation loc = rc.getLocation();

        if (!rc.canSenseLocation(cat.location)) {
            if (rc.canTurn()) rc.turn(loc.directionTo(cat.location));
            else return;
        } else if (!rc.canSenseRobotAtLocation(cat.location))
            return;

        if (rc.canAttack(loc.add(rc.getDirection()))) {
            rc.attack(loc.add(rc.getDirection()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateLeft()))) {
            rc.attack(loc.add(rc.getDirection().rotateLeft()));
        } else if (rc.canAttack(loc.add(rc.getDirection().rotateRight()))) {
            rc.attack(loc.add(rc.getDirection().rotateRight()));
        }
    }

    static void tryBlockCat(boolean allowDirt) throws GameActionException {
        if (Robot.closeCat != null
                && Robot.rc.getLocation().distanceSquaredTo(Robot.closeCat.location) <= 25
                && Robot.rc.getRoundNum() - Robot.placeTrapTurn > 2) {
            Direction dir = Robot.closeCat.getLocation().directionTo(Robot.rc.getLocation());
            boolean placed = false;
            for (int i=7; i>=0; i--) {
                MapLocation target;
                switch (dir) {
                    case NORTH, EAST, NORTHEAST -> {
                        target = Robot.closeCat.location.add(dir).add(dir);
                    }
                    default -> {
                        target = Robot.closeCat.location.add(dir);
                    }
                }

                if (Robot.rc.canPlaceCatTrap(target)) {
                    Robot.rc.placeCatTrap(target);
                    placed = true;
                } else if (Robot.rc.canPlaceDirt(target) && allowDirt) {
                    Robot.rc.placeDirt(target);
                    placed = true;
                }

                if (placed) {
                    Robot.placeTrapTurn = Robot.rc.getRoundNum();
                    break;
                }

                dir = dir.rotateRight();
            }
        }
    }

    static void tryDirtFillup() throws GameActionException {
        if (Robot.rc.getDirt() > 5 || !Robot.rc.isActionReady()) return;

        Direction dir = Robot.rc.getDirection();
        MapLocation loc = Robot.rc.getLocation();
        if (Robot.rc.canRemoveDirt(loc.add(dir))) {
            Robot.rc.removeDirt(loc.add(dir));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateRight()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateRight()));
        } else if (Robot.rc.canRemoveDirt(loc.add(dir.rotateLeft()))) {
            Robot.rc.removeDirt(loc.add(dir.rotateLeft()));
        }
    }

    static void microRatMovement() throws GameActionException {
        if (!rc.isMovementReady()) return;

        Direction bestDir = null;
        int bestScore = -Constants.INF;
        Direction bestShouldTurn = null;

        for (int i=8; i>=0; i--) {
            Direction dir = Constants.allDirections[i];
            if (!rc.canMove(dir) && dir != Direction.CENTER) continue;

            MapLocation dest = rc.getLocation().add(dir);
            RobotInfo closestEnemy = Cache.closestEnemy(dest);

            int score = -Cache.getNumCloseEnemy(dest) * 300;

            Direction turnDir = null;
            if (closestEnemy.location.distanceSquaredTo(dest) <= 2) {
                if (Util.ratCanAttack(closestEnemy, dest)) {
                    if (rc.getHealth() <= closestEnemy.health - 10) score -= 1000;
                    else if (Robot.rc.isActionReady()) {
                        if (rc.getHealth() > closestEnemy.health + 10) score += 300;
                        else score += 100;
                    }
                } else if (Robot.rc.isActionReady() && (Robot.rc.canTurn()
                        || Util.ratCanAttack(dest, Robot.rc.getDirection(), closestEnemy.location))) {
                    score += 800;

                    if (!Util.ratCanAttack(dest, Robot.rc.getDirection(), closestEnemy.location))
                        turnDir = dest.directionTo(closestEnemy.location);
                }
            } else if ((Cache.enemyCacheSize <= Cache.allyCacheSize || closestEnemy.carryingRobot != null && Cache.enemyCacheSize <= Cache.allyCacheSize-1)
                    && rc.getCarrying() == null) { // encourage chasing
                int dist = Navigation.BellmanFordNavigator.getBFDist(false, dest);
                score -= dist == Constants.INF ? 100000 : 10000 * (dist + 3);
            } else if (Cache.enemyCacheSize > Cache.allyCacheSize+1 ||  rc.getCarrying() != null) { // encourage backing away
                int dist = Navigation.BellmanFordNavigator.getBFDist(false, dest);
                score += dist == Constants.INF ? 1000 : 100 * dist;
            }

            if (dir == Direction.CENTER && rc.isActionReady() && dest.distanceSquaredTo(closestEnemy.location) <= 2) {
                score += 300;
            }

            if (score > bestScore) {
                bestDir = dir;
                bestScore = score;
                bestShouldTurn = turnDir;
            }
        }

        if (bestDir != Direction.CENTER && rc.canMove(bestDir)) {
            if (bestShouldTurn != Direction.CENTER && rc.canTurn() && bestShouldTurn != null
                    && !rc.getDirection().equals(bestDir) && !rc.getDirection().equals(bestShouldTurn))
                rc.turn(bestShouldTurn);

            rc.move(bestDir);

            if (bestShouldTurn != Direction.CENTER && rc.canTurn()
                    && bestShouldTurn != null && !rc.getDirection().equals(bestShouldTurn))
                rc.turn(bestShouldTurn);
        } else {
            if (bestShouldTurn != Direction.CENTER && rc.canTurn()
                    && bestShouldTurn != null && !rc.getDirection().equals(bestShouldTurn))
                rc.turn(bestShouldTurn);
        }
    }
}
