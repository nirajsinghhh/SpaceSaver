package com.spacesaver.service;

import com.spacesaver.model.DriveInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DriveService {

    private static final Logger LOG = Logger.getLogger(DriveService.class.getName());

    public List<DriveInfo> listDrives() {
        List<DriveInfo> drives = new ArrayList<>();
        File[] roots = File.listRoots();
        if (roots == null) {
            return drives;
        }
        for (File root : roots) {
            try {
                long total = root.getTotalSpace();
                if (total <= 0) {
                    continue; // empty card reader, unavailable drive, etc.
                }
                drives.add(new DriveInfo(root.getPath(), total, root.getUsableSpace()));
            } catch (SecurityException e) {
                LOG.log(Level.WARNING, "Cannot read drive " + root, e);
            }
        }
        drives.sort(Comparator.comparing(DriveInfo::root));
        return drives;
    }
}