export interface Student {
  id?: number;
  name: string;
  email: string;
  phone?: string;
  rollNumber?: string;
  branch?: string;
  graduationYear?: number;
  cgpa?: number;
  backlogs?: number;
  skills?: string[];
  resumeUrl?: string;
}

export interface AcademicChangeRequest {
  id: number;
  studentId: number;
  studentName: string;
  studentEmail: string;
  rollNumber?: string;
  currentBranch?: string;
  requestedBranch?: string;
  currentCgpa?: number;
  requestedCgpa?: number;
  currentRollNumber?: string;
  requestedRollNumber?: string;
  currentBacklogs?: number;
  requestedBacklogs?: number;
  currentGraduationYear?: number;
  requestedGraduationYear?: number;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  requestedAt: string;
  reviewedAt?: string;
  reviewerEmail?: string;
  rejectionReason?: string;
}
