// --- Student ---
export interface Student {
  id: number;
  email: string;
  collegeId: string;
  graduationYear: number;
  branch: string;
  cgpaRange: string;
  anonymizedId: string;
  leetcodeCount: number;
  leetcodeEasy: number;
  leetcodeMedium: number;
  leetcodeHard: number;
  contestRating: number | null;
  skillVector: number[]; // [DP, Graphs, Trees, Arrays, Strings]
  createdAt: string;
  lastLogin: string | null;
  isActive: boolean;
}

export interface StudentProfile extends Student {
  totalApplications: number;
  offersReceived: number;
  successRate: number;
  sectorsApplied: string[];
  lastApplicationDate: string | null;
  role?: 'STUDENT' | 'ADMIN' | 'TPO';
  // Admin RBAC fields (null when not an admin)
  isAdmin?: boolean;
  adminLevel?: AdminLevel;
  adminAccessLevel?: number;
  scope?: string;
  permissions?: string[];
  /** False until the sign-up link is opened. Missing on sessions saved before confirmation existed. */
  emailVerified?: boolean;
}

// --- Admin RBAC ---
export type AdminLevel = 'SYSTEM_ADMIN' | 'DIRECTOR' | 'ASSOCIATE' | 'MODERATOR';

export interface AdminUserSummary {
  id: number;
  studentId: number;
  email: string;
  anonymizedId: string;
  level: AdminLevel;
  roleName: string;
  accessLevel: number;
  scope: string;
  department: string | null;
  isActive: boolean;
  assignedAt: string;
  revokedAt: string | null;
}

export interface AuditLogEntry {
  id: number;
  adminEmail: string;
  action: string;
  targetType: string;
  targetId: number | null;
  changeReason: string | null;
  endpoint: string | null;
  httpMethod: string | null;
  createdAt: string;
}

export interface AssignRoleRequest {
  level: AdminLevel;
  scope: string;
  department?: string;
}

export interface RevokeRoleRequest {
  reason: string;
}

export interface FlagExperienceRequest {
  reason: string;
}

export interface RevisionRequest {
  note: string;
}

export interface NotificationRequest {
  recipientGroup: string;
  message: string;
}

export interface AdminDashboardStats {
  totalStudents: number;
  totalCompanies: number;
  totalExperiences: number;
  totalApplications: number;
  activeUsers: number;
  pendingVerifications: number;
  totalAdmins: number;
}

export interface PlacementCompanyStat {
  company: string;
  successRate: number;
  offers: number;
  applications: number;
}

export interface PlacementReport {
  byCompany: PlacementCompanyStat[];
  totalApplications: number;
  totalOffers: number;
  successRate: number;
  offCampusApplications?: number;
  studentsPlacedOnCampus?: number;
  studentsPlacedAnyChannel?: number;
  onCampusPlacementRate?: number;
  /** Students placed through any channel (campus or off-campus) / all students */
  honestPlacementRate?: number;
}

export interface ModerationQueueItem {
  id: number;
  flagReason?: string;
}

export interface ApiError {
  response?: { status?: number; data?: { message?: string } };
  message?: string;
}

// --- Company ---
export interface Company {
  id: number;
  name: string;
  sector: string; // 'Product' | 'Service' | 'Trading' | 'Consulting'
  headquartersLocation: string;
  website: string;
  visitFrequency: string;
  typicalRoles: string[];
  avgCtcRange: string;
  totalApplications: number;
  totalOffers: number;
  avgSuccessRate: number;
  createdAt: string;
  updatedAt: string;
}

export interface CompanyWithProcess extends Company {
  currentProcess: InterviewProcess | null;
  recentExperiences: InterviewExperience[];
  roundStats: RoundStats[];
}

// --- Interview Process ---
export interface InterviewProcess {
  id: number;
  companyId: number;
  academicYear: string;
  semester: string;
  rounds: ProcessRound[];
  verifiedCount: number;
  lastVerifiedAt: string | null;
  isCurrent: boolean;
}

export interface ProcessRound {
  roundNumber: number;
  roundType: string;
  topics: string[];
  durationMinutes: number;
  avgEliminationRate: number;
}

// --- Application Journey ---
export interface ApplicationJourney {
  id: number;
  companyId: number | null;
  applicationType: 'On-Campus' | 'Off-Campus';
  applicationDate: string;
  finalOutcome: 'Selected' | 'Rejected' | 'In Progress' | 'Withdrew';
  finalRoundReached: number | null;
  compensationOffered: number | null;
  roleOffered: string | null;
  createdAt: string;
  // Joined data
  companyName?: string;
  companySector?: string;
}

// --- Round Attempt ---
export interface RoundAttempt {
  id: number;
  journeyId: number;
  roundNumber: number;
  roundType: string;
  outcome: 'Passed' | 'Failed' | 'Pending';
  difficultyPerceived: number; // 1-5
  attemptedAt: string | null;
  resultReceivedAt: string | null;
  createdAt: string;
}

// --- Interview Experience ---
export interface InterviewExperience {
  id: number;
  questionsAsked: string;
  topics: string[];
  preparationTips: string;
  difficultyRating: number; // 1-5
  helpfulCount: number;
  verified: boolean;
  createdAt: string;
  // Joined data
  studentAnonymizedId?: string;
  roundNumber?: number;
  roundType?: string;
  companyId?: number;
  companyName?: string;
  outcome?: string;
  /** The signed-in student already marked this helpful */
  votedByMe?: boolean;
}

// --- Analytics ---
export interface ReadinessAnalysis {
  company: string;
  companyId: number;
  similarStudentsCount: number;
  similarStudentsSuccessRate: number;
  overallSuccessRate: number;
  /** Students selected here who filled in their skills: the benchmark size */
  selectedStudentsCount: number;
  /** False until the student has rated their skills on the Profile page */
  profileComplete: boolean;
  yourStrengths: SkillAssessment[];
  focusAreas: SkillGap[];
}

export interface SkillAssessment {
  topic: string;
  yourScore: number;
  targetScore: number;
  status: 'STRONG' | 'ADEQUATE' | 'WEAK';
}

export interface SkillGap {
  topic: string;
  yourScore: number;
  targetScore: number;
  gap: number;
  recommendation: string;
  prevalence: string;
}


export interface RoundStats {
  roundNumber: number;
  roundType: string;
  totalAttempts: number;
  passedCount: number;
  failedCount: number;
  eliminationRate: number;
  avgDifficulty: number;
  topTopics: string[];
}

export interface DashboardStats {
  totalApplications: number;
  totalOffers: number;
  successRate: number;
  companiesExplored: number;
  experiencesLogged: number;
  recentActivity: ActivityItem[];
  applicationsByMonth: ChartDataPoint[];
  outcomeDistribution: ChartDataPoint[];
}

export interface ActivityItem {
  id: number;
  type: 'application' | 'experience' | 'offer';
  title: string;
  subtitle: string;
  timestamp: string;
}

export interface ChartDataPoint {
  name: string;
  value: number;
  color?: string;
}

// --- API ---
export interface ApiResponse<T> {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
}

export interface PaginatedResponse<T> {
  items: T[];
  total: number;
  page: number;
  pageSize: number;
  hasMore: boolean;
}

// --- Auth ---
export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  collegeId: string;
  graduationYear: number;
  branch: string;
  cgpaRange: string;
}

export interface AuthResponse {
  token: string;
  refreshToken: string;
  tokenType?: string;
  user: StudentProfile;
}

// --- Profile ---
export interface UpdateProfileRequest {
  leetcodeEasy: number;
  leetcodeMedium: number;
  leetcodeHard: number;
  contestRating: number | null;
  /** Self-rated 0..1 for DP, Graphs, Trees, Arrays, Strings */
  skillVector: number[];
}

// --- Notifications ---
export interface NotificationItem {
  id: number;
  message: string;
  /** In-app path to open, e.g. /companies/3 */
  link?: string;
  createdAt: string;
  unread: boolean;
}

export interface NotificationFeed {
  items: NotificationItem[];
  unreadCount: number;
}

// --- Log Experience ---
export interface LogExperienceRequest {
  companyId: number;
  applicationType: 'On-Campus' | 'Off-Campus';
  applicationDate: string;
  finalOutcome: 'Selected' | 'Rejected' | 'In Progress' | 'Withdrew';
  /** Offer in LPA, only sent when Selected */
  compensationOffered?: number;
  roleOffered?: string;
  rounds: LogRoundData[];
}

// --- Experience search ---
export interface SearchParams {
  q?: string;
  topic?: string[];
  roundType?: string;
  companyId?: number;
  outcome?: string;
  difficulty?: number;
  page?: number;
}

export interface FacetValue {
  value: string;
  label: string;
  count: number;
}

export type FacetName = 'topic' | 'roundType' | 'company' | 'difficulty' | 'outcome';

export interface SearchResult {
  items: InterviewExperience[];
  total: number;
  page: number;
  pageSize: number;
  facets: Partial<Record<FacetName, FacetValue[]>>;
  engine: 'elasticsearch' | 'database';
}

// --- Insights ---
export interface TopicShare {
  topic: string;
  count: number;
  share: number;
}

export interface RejectionPattern {
  roundNumber: number;
  roundType: string;
  rejections: number;
  companies: number;
  campusEliminationRate: number;
  /** Pass rate of the students most like you at this round; absent when none reached it */
  cohortPassRate?: number;
  cohortSize: number;
  yourPassRate: number;
  commonTopics: TopicShare[];
  recommendation: string;
}

export interface RejectionAnalysis {
  totalRejections: number;
  minRejections: number;
  patterns: RejectionPattern[];
}

export interface PlacementStats {
  batch: number;
  batchStudents: number;
  placedOnCampus: number;
  placedOffCampusOnly: number;
  onCampusRate: number;
  honestRate: number;
}

/** Absent figures mean locked (not a contributor yet) or too few reports to stay anonymous. */
export interface CompensationStats {
  unlocked: boolean;
  yourContributions: number;
  contributionsRequired: number;
  sampleSize: number;
  minSampleSize: number;
  median?: number;
  low?: number;
  high?: number;
  distribution: ChartDataPoint[];
}

export interface StudentSettings {
  emailInstant: boolean;
  emailDigest: boolean;
  /** False when the server has no SMTP configured */
  emailAvailable: boolean;
}

export type ApplicationTypeFilter = 'all' | 'On-Campus' | 'Off-Campus';

export interface LogRoundData {
  roundNumber: number;
  roundType: string;
  outcome: 'Passed' | 'Failed' | 'Pending';
  difficulty: number;
  questionsAsked: string;
  topics: string[];
  preparationTips: string;
}

// --- Auth Context ---
export interface AuthContextType {
  user: StudentProfile | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  isAdmin: boolean;
  adminLevel: AdminLevel | null;
  hasPermission: (permission: string) => boolean;
  login: (credentials: LoginRequest) => Promise<StudentProfile>;
  register: (data: RegisterRequest) => Promise<void>;
  logout: () => void;
  markEmailVerified: () => void;
  error: string | null;
  clearError: () => void;
}

// --- Filters ---
export interface CompanyFilters {
  search: string;
  sector: string;
  sortBy: 'name' | 'successRate' | 'totalApplications' | 'avgCtc';
  sortOrder: 'asc' | 'desc';
}
