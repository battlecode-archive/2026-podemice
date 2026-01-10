package DaftPunk;

import battlecode.common.GameActionException;

public class MicroManager {
    static void tryAttackTrap() throws GameActionException {
        Robot.rc.placeRatTrap(Robot.rc.getLocation().add(Robot.rc.getDirection()).add(Robot.rc.getDirection()));
    }
}
