export type EmploymentType = 'FULL_TIME' | 'INTERNSHIP' | 'INTERNSHIP_PPO' | 'PART_TIME' | 'CONTRACT';

export const EMPLOYMENT_TYPES: { value: EmploymentType; label: string }[] = [
  { value: 'FULL_TIME', label: 'Full-time' },
  { value: 'INTERNSHIP', label: 'Internship' },
  { value: 'INTERNSHIP_PPO', label: 'Internship + PPO' },
  { value: 'PART_TIME', label: 'Part-time' },
  { value: 'CONTRACT', label: 'Contract' },
];

export function employmentTypeLabel(value: string | null | undefined): string {
  return EMPLOYMENT_TYPES.find((t) => t.value === value)?.label ?? 'Not specified';
}

/** A job opportunity as returned by GET /api/opportunities. */
export interface Opportunity {
  id: number;
  title: string;
  companyId: number;
  companyName: string;
  description?: string;
  requiredSkills: string[];
  eligibleBranches: string[];
  ctcLpa?: number;
  location?: string;
  employmentType?: EmploymentType | null;
  applicationDeadline?: string; // yyyy-MM-dd
  openings?: number;
  minCgpa?: number | null;
  maxBacklogs?: number | null;
  externalApplyUrl?: string | null;
  postedAt?: string; // ISO timestamp
  postedBy: string;
  likeCount: number;
  likedByMe: boolean;
  canManage: boolean;
}

export interface OpportunityRequest {
  companyId?: number | null;
  title: string;
  description: string;
  requiredSkills: string[];
  ctcLpa: number;
  location: string;
  employmentType: EmploymentType;
  applicationDeadline: string;
  openings: number;
  externalApplyUrl?: string | null;
}

export interface LikeResponse {
  jobId: number;
  likeCount: number;
  likedByMe: boolean;
}
