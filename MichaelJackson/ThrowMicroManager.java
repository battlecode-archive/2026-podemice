package MichaelJackson;

import battlecode.common.Direction;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotInfo;

public class ThrowMicroManager {
    static void tryThrow() throws GameActionException {
        if (!Robot.rc.canTurn() || Robot.rc.getActionCooldownTurns() >= 10) return;

        MapLocation bestThrowTarget = null;
        Direction bestThrowDirection = null;
        int bestThrowScore = -Constants.INF;
        boolean friendlyThrow = false;

        if (Robot.rc.getCarrying() == null) {
            for (int i=7; i>=0; i--) {
                Direction dir = Constants.directions[i];
                MapLocation loc = Robot.rc.getLocation().add(dir);

                if (Robot.rc.canSenseRobotAtLocation(loc)) {
                    RobotInfo ri = Robot.rc.senseRobotAtLocation(loc);
                    if (!Robot.rc.canCarryRat(ri.location)) continue;

                    if (ri.getTeam().equals(Robot.rc.getTeam())) {
                        continue;
                        // ignore throwing our own team for now
//                        Direction throwDir = ri.direction;
//                        int throwEval = evaluateFriendlyThrow(throwDir, ri);
//                        if (throwEval > bestThrowScore) {
//                            bestThrowScore = throwEval;
//                            bestThrowDirection = throwDir;
//                            bestThrowTarget = ri.location;
//                            friendlyThrow = true;
//                        }
                    } else {
                        for (int j=7; j>=0; j--) {
                            Direction throwDir = Constants.directions[j];
                            int throwEval = evaluateEnemyThrow(throwDir, ri);
                            if (throwEval > bestThrowScore) {
                                bestThrowScore = throwEval;
                                bestThrowDirection = throwDir;
                                bestThrowTarget = ri.location;
                                friendlyThrow = false;
                            }
                        }
                    }
                }
            }
        } else {
            RobotInfo ri = Robot.rc.getCarrying();
            for (int j=7; j>=0; j--) {
                Direction throwDir = Constants.directions[j];
                int throwEval = evaluateEnemyThrow(throwDir, ri);
                if (throwEval > bestThrowScore) {
                    bestThrowScore = throwEval;
                    bestThrowDirection = throwDir;
                    bestThrowTarget = ri.location;
                    friendlyThrow = false;
                }
            }
        }

        if (bestThrowScore > 0) {
            if (Robot.rc.getCarrying() == null) Robot.rc.carryRat(bestThrowTarget);
            Robot.rc.turn(bestThrowDirection);

            if (friendlyThrow) {
                int dist = 0;
                MapLocation loc = Robot.rc.getLocation(), otherLoc;
                while (Robot.rc.onTheMap(otherLoc = Util.addMultipleDir(loc, bestThrowDirection, dist)) && dist < 9 &&
                        Robot.rc.canSenseLocation(otherLoc) && !Robot.rc.canSenseRobotAtLocation(otherLoc)) dist++;

                if (!Robot.rc.canSenseLocation(otherLoc)) {
                    Robot.rc.dropRat(Robot.rc.getLocation().directionTo(bestThrowTarget));
                    return;
                }
            } else {
                if (!Robot.rc.canThrowRat()) {
                    // that's fine
//                    Robot.rc.dropRat(Robot.rc.getLocation().directionTo(bestThrowTarget).opposite());
                }
            }

            if (Robot.rc.canThrowRat())
                Robot.rc.throwRat();
            else if (friendlyThrow)
                Robot.rc.dropRat(Robot.rc.getLocation().directionTo(bestThrowTarget));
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
        if (!Robot.rc.onTheMap(loc.add(dir)) || Robot.directTiles[x+dir.dx][y+dir.dy] != 1)
            return -Constants.INF;

        while (dist < 9 && Robot.rc.onTheMap(Util.addMultipleDir(loc, dir, dist)) &&
                Robot.directTiles[x+dist*dir.dx][y+dist*dir.dy] == 1) dist++;

        dist--;
        return (ri.getRawCheeseAmount() + 110 - ri.getHealth()) * (dist == 8 ? 0 : (2 + dist / 2));
    }
}
