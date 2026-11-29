package com.rescuelink.model;

import java.time.LocalDateTime;
import java.util.List;

public record SystemReport(String title,LocalDateTime generatedAt,String generatedBy,List<ReportSection> sections) { }
