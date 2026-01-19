package OneRepublic;

import battlecode.common.*;

public class ThrowMicroManager {
    static int pickupTurn = -Constants.INF;

    static void tryPickup() throws GameActionException {
        if (Robot.rc.getActionCooldownTurns() >= GameConstants.COOLDOWN_LIMIT || Robot.rc.getCarrying() != null)
            return;

        MapLocation bestPickupTarget = null;
        int bestPickupScore = -Constants.INF;

        for (int i=7; i>=0; i--) {
            Direction dir = Constants.directions[i];
            MapLocation loc = Robot.rc.getLocation().add(dir);

            if (Robot.rc.canSenseRobotAtLocation(loc)) {
                RobotInfo ri = Robot.rc.senseRobotAtLocation(loc);
                if (!Robot.rc.canCarryRat(ri.location) || ri.team == Robot.rc.getTeam()) continue;

                int score = 100 - ri.health + ri.cheeseAmount;
                if (ri.carryingRobot != null) score += 1000;

                if (score > bestPickupScore) {
                    bestPickupTarget = loc;
                    bestPickupScore = score;
                }
            }
        }

        if (bestPickupTarget != null) {
            Robot.rc.carryRat(bestPickupTarget);
            pickupTurn = Robot.rc.getRoundNum();
        }
    }

    static void tryThrow() throws GameActionException {
        Debug.appendWord("START THROW: ");
        if (!Robot.rc.canTurn() || Robot.rc.getActionCooldownTurns() >= GameConstants.COOLDOWN_LIMIT || Robot.rc.getCarrying() == null)
            return;

        int bestThrowScore = -Constants.INF;
        Direction bestThrowDirection = null;

        for (int i=7; i>=0; i--) {
            Direction dir = Constants.directions[i];
            int score = evaluateEnemyThrow(dir, Robot.rc.getCarrying());

            if (score > bestThrowScore) {
                bestThrowScore = score;
                bestThrowDirection = dir;
            }
        }

//        bestThrowScore += Cache.getNumCloseEnemy(Robot.rc.getLocation()) * 10;
        Debug.appendWord("Throw score: " + bestThrowScore + ",");

        if (bestThrowScore >= 100 || Robot.rc.getRoundNum() - pickupTurn > 7 && bestThrowScore > -Constants.INF) {
            Robot.rc.turn(bestThrowDirection);
            if (Robot.rc.canThrowRat())
                Robot.rc.throwRat();
        }
    }

    static int evaluateFriendlyThrow(Direction dir, RobotInfo ri) {
        if (ri == null || !dir.equals(ri.direction)) return -Constants.INF;

        int dist = 0;
        MapLocation loc = Robot.rc.getLocation();
        int x = loc.x, y = loc.y;
        while (dist < 9 && Robot.rc.onTheMap(Util.addMultipleDir(loc, dir, dist)) &&
            Robot.directTiles[x+dist*dir.dx][y+dist*dir.dy] == 1) dist++;

        dist--;
        return (ri.getRawCheeseAmount() + 10) * (dist == 8 ? 1 : 0);
    }

    static int evaluateEnemyThrow(Direction dir, RobotInfo ri) {
        if (ri == null) return -Constants.INF;

        int dist = 0;
        MapLocation loc = Robot.rc.getLocation();
        int x = loc.x, y = loc.y;

        // can't throw
        if (!Robot.rc.onTheMap(loc.add(dir)) || Robot.directTiles[x+dir.dx][y+dir.dy] == -1)
            return -Constants.INF;

        while (dist++ < 8) {
            MapLocation dest = Util.addMultipleDir(loc, dir, dist);

            if (!Robot.rc.onTheMap(dest)) return dist * 10;
            else if (Robot.directTiles[dest.x][dest.y] == -1) return dist * 20;

            RobotInfo robotAt = Cache.robotAt(dest);
            if (robotAt != null) {
                if (robotAt.team == Robot.rc.getTeam()) return -100 + dist;
                else if (robotAt.team == Team.NEUTRAL) return 200 - dist;
                else return 500 - dist;
            }
        }

        return dist * 10;
    }
}
