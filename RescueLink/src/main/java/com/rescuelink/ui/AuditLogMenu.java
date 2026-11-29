package com.rescuelink.ui;

import com.rescuelink.dao.ActivityLogDao;
import com.rescuelink.dao.DataAccessException;
import com.rescuelink.model.ActivityLog;
import com.rescuelink.model.AccessDeniedException;
import com.rescuelink.model.User;
import com.rescuelink.util.DateTimeUtil;

import java.util.List;

/** Administrator-only console view for the system-wide RescueLink audit trail. */
final class AuditLogMenu {

    private final ActivityLogDao activityLogDao;
    private final ConsoleInput input;

    AuditLogMenu(ActivityLogDao activityLogDao, ConsoleInput input) {
        this.activityLogDao = activityLogDao;
        this.input = input;
    }

    void run(User administrator) {
        boolean viewing = true;
        while (viewing) {
            TerminalUi.banner("SYSTEM AUDIT LOGS", "Account activity and RescueLink record changes");
            System.out.println("  1  View all system logs");
            System.out.println("  2  Filter logs by user ID");
            System.out.println("  0  Return to administrator menu");
            int choice = input.readInt("  Select an option: ", 0, 2);
            try {
                switch (choice) {
                    case 1 -> printLogs(activityLogDao.getAllLogs(administrator));
                    case 2 -> {
                        int userId = input.readInt("  User ID: ", 1, Integer.MAX_VALUE);
                        printLogs(activityLogDao.getLogsByUserId(administrator, userId));
                    }
                    default -> viewing = false;
                }
            } catch (DataAccessException e) {
                System.out.println("Could not read the audit logs: " + e.getMessage());
            } catch (AccessDeniedException e) {
                System.out.println("Access denied: " + e.getMessage());
                return;
            }
        }
    }

    private void printLogs(List<ActivityLog> logs) {
        TerminalUi.section("AUDIT LOG ENTRIES (" + logs.size() + ")");
        if (logs.isEmpty()) {
            System.out.println("  No audit log entries were found.");
            return;
        }
        List<List<String>> rows = new java.util.ArrayList<>();
        for (ActivityLog log : logs) {
            String description = log.username() + ": "
                    + (log.changeSummary() == null ? "" : log.changeSummary());
            if (log.affectedTable() != null) {
                description += " [" + log.affectedTable()
                        + (log.affectedRecordId() == null ? "" : " #" + log.affectedRecordId()) + "]";
            }
            rows.add(List.of(Integer.toString(log.logId()), Integer.toString(log.userId()),
                    log.actionType(), description, DateTimeUtil.format(log.timestamp())));
        }
        ConsoleTable.print(List.of("LOG ID", "USER ID", "ACTION", "DESCRIPTION", "TIMESTAMP"), rows);
    }

}
