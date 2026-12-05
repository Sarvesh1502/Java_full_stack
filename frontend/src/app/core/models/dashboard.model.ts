export interface DashboardStats {
  totalStudents: number;
  totalCompanies: number;
  totalJobs: number;
  totalApplications: number;
  totalPlacements: number;
  applicationsByStatus: Record<string, number>;
  placedStudents?: number;
  placementRate?: number;
  averagePackageLpa?: number | null;
  highestPackageLpa?: number | null;
  openJobs?: number;
  placementsByCompany?: Record<string, number>;
  placementsByBranch?: Record<string, number>;
}
