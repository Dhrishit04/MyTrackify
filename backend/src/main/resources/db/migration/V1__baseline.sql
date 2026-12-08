-- Baseline: the schema Hibernate generated for the entities as of commit 6cb4935.
-- Existing databases are baselined at V1 (spring.flyway.baseline-on-migrate), so this only runs on empty ones.

CREATE TABLE public.admin_audit_log (
    id bigint NOT NULL,
    action character varying(255) NOT NULL,
    change_reason text,
    created_at timestamp(6) without time zone NOT NULL,
    endpoint character varying(255),
    http_method character varying(255),
    ip_address character varying(255),
    new_value text,
    old_value text,
    target_id bigint,
    target_type character varying(255),
    user_agent character varying(255),
    admin_user_id bigint,
    CONSTRAINT admin_audit_log_action_check CHECK (((action)::text = ANY ((ARRAY['CREATED_COMPANY'::character varying, 'UPDATED_COMPANY'::character varying, 'ARCHIVED_COMPANY'::character varying, 'VERIFIED_PROCESS'::character varying, 'UPDATED_PROCESS'::character varying, 'VERIFIED_EXPERIENCE'::character varying, 'FLAGGED_EXPERIENCE'::character varying, 'MERGED_EXPERIENCES'::character varying, 'REQUESTED_REVISION'::character varying, 'SUSPENDED_USER'::character varying, 'DELETED_USER'::character varying, 'RESET_PASSWORD'::character varying, 'ASSIGNED_ROLE'::character varying, 'REVOKED_ROLE'::character varying, 'EXPORTED_DATA'::character varying, 'SENT_NOTIFICATION'::character varying, 'VIEWED_SALARY_DATA'::character varying])::text[])))
);

CREATE SEQUENCE public.admin_audit_log_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.admin_audit_log_id_seq OWNED BY public.admin_audit_log.id;

CREATE TABLE public.admin_role_permissions (
    role_id bigint NOT NULL,
    permission character varying(255)
);

CREATE TABLE public.admin_roles (
    id bigint NOT NULL,
    access_level integer NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    description text,
    level character varying(255) NOT NULL,
    role_name character varying(255) NOT NULL,
    updated_at timestamp(6) without time zone,
    CONSTRAINT admin_roles_level_check CHECK (((level)::text = ANY ((ARRAY['SYSTEM_ADMIN'::character varying, 'DIRECTOR'::character varying, 'ASSOCIATE'::character varying, 'MODERATOR'::character varying])::text[])))
);

CREATE SEQUENCE public.admin_roles_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.admin_roles_id_seq OWNED BY public.admin_roles.id;

CREATE TABLE public.admin_users (
    id bigint NOT NULL,
    assigned_at timestamp(6) without time zone NOT NULL,
    department character varying(255),
    is_active boolean NOT NULL,
    last_active_at timestamp(6) without time zone,
    revocation_reason text,
    revoked_at timestamp(6) without time zone,
    scope character varying(255) NOT NULL,
    role_id bigint NOT NULL,
    assigned_by bigint,
    student_id bigint NOT NULL
);

CREATE SEQUENCE public.admin_users_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.admin_users_id_seq OWNED BY public.admin_users.id;

CREATE TABLE public.application_journeys (
    id bigint NOT NULL,
    application_date date NOT NULL,
    application_type character varying(50),
    compensation_offered numeric(10,2),
    created_at timestamp(6) without time zone,
    final_outcome character varying(50) NOT NULL,
    final_round_reached integer,
    role_offered character varying(255),
    updated_at timestamp(6) without time zone,
    process_id bigint,
    student_id bigint NOT NULL
);

CREATE SEQUENCE public.application_journeys_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.application_journeys_id_seq OWNED BY public.application_journeys.id;

CREATE TABLE public.companies (
    id bigint NOT NULL,
    avg_ctc_range character varying(50),
    avg_success_rate numeric(5,2),
    created_at timestamp(6) without time zone,
    headquarters_location character varying(255),
    name character varying(255) NOT NULL,
    sector character varying(100),
    total_applications integer,
    total_offers integer,
    typical_roles character varying(500),
    updated_at timestamp(6) without time zone,
    visit_frequency character varying(50),
    website character varying(500)
);

CREATE SEQUENCE public.companies_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.companies_id_seq OWNED BY public.companies.id;

CREATE TABLE public.interview_experiences (
    id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    difficulty_rating integer,
    flag_reason text,
    flagged boolean,
    helpful_count integer,
    interviewer_focus text,
    merged_into_id bigint,
    preparation_tips text,
    questions_asked text NOT NULL,
    revision_note text,
    revision_requested boolean,
    suggested_tags text,
    topics character varying(500),
    updated_at timestamp(6) without time zone,
    verified boolean,
    attempt_id bigint NOT NULL
);

CREATE SEQUENCE public.interview_experiences_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.interview_experiences_id_seq OWNED BY public.interview_experiences.id;

CREATE TABLE public.interview_processes (
    id bigint NOT NULL,
    academic_year character varying(20) NOT NULL,
    created_at timestamp(6) without time zone,
    is_current boolean,
    last_verified_at timestamp(6) without time zone,
    rounds text,
    semester character varying(20),
    updated_at timestamp(6) without time zone,
    verified_count integer,
    company_id bigint NOT NULL
);

CREATE SEQUENCE public.interview_processes_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.interview_processes_id_seq OWNED BY public.interview_processes.id;

CREATE TABLE public.notifications (
    id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    link character varying(200),
    message character varying(1000) NOT NULL,
    recipient_group character varying(30),
    recipient_student_id bigint
);

CREATE SEQUENCE public.notifications_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.notifications_id_seq OWNED BY public.notifications.id;

CREATE TABLE public.round_attempts (
    id bigint NOT NULL,
    attempted_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    difficulty_perceived integer,
    outcome character varying(50) NOT NULL,
    result_received_at timestamp(6) without time zone,
    round_number integer NOT NULL,
    round_type character varying(100),
    journey_id bigint NOT NULL
);

CREATE SEQUENCE public.round_attempts_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.round_attempts_id_seq OWNED BY public.round_attempts.id;

CREATE TABLE public.saved_companies (
    id bigint NOT NULL,
    company_id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    student_id bigint NOT NULL
);

CREATE SEQUENCE public.saved_companies_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.saved_companies_id_seq OWNED BY public.saved_companies.id;

CREATE TABLE public.students (
    id bigint NOT NULL,
    anonymized_id character varying(50) NOT NULL,
    branch character varying(100) NOT NULL,
    cgpa_range character varying(20),
    college_id character varying(50) NOT NULL,
    contest_rating integer,
    created_at timestamp(6) without time zone,
    email character varying(255) NOT NULL,
    graduation_year integer NOT NULL,
    is_active boolean,
    last_login timestamp(6) without time zone,
    leetcode_count integer,
    leetcode_easy integer,
    leetcode_hard integer,
    leetcode_medium integer,
    notifications_seen_at timestamp(6) without time zone,
    password_hash character varying(255) NOT NULL,
    role character varying(20),
    skill_vector character varying(500)
);

CREATE SEQUENCE public.students_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.students_id_seq OWNED BY public.students.id;

ALTER TABLE ONLY public.admin_audit_log ALTER COLUMN id SET DEFAULT nextval('public.admin_audit_log_id_seq'::regclass);

ALTER TABLE ONLY public.admin_roles ALTER COLUMN id SET DEFAULT nextval('public.admin_roles_id_seq'::regclass);

ALTER TABLE ONLY public.admin_users ALTER COLUMN id SET DEFAULT nextval('public.admin_users_id_seq'::regclass);

ALTER TABLE ONLY public.application_journeys ALTER COLUMN id SET DEFAULT nextval('public.application_journeys_id_seq'::regclass);

ALTER TABLE ONLY public.companies ALTER COLUMN id SET DEFAULT nextval('public.companies_id_seq'::regclass);

ALTER TABLE ONLY public.interview_experiences ALTER COLUMN id SET DEFAULT nextval('public.interview_experiences_id_seq'::regclass);

ALTER TABLE ONLY public.interview_processes ALTER COLUMN id SET DEFAULT nextval('public.interview_processes_id_seq'::regclass);

ALTER TABLE ONLY public.notifications ALTER COLUMN id SET DEFAULT nextval('public.notifications_id_seq'::regclass);

ALTER TABLE ONLY public.round_attempts ALTER COLUMN id SET DEFAULT nextval('public.round_attempts_id_seq'::regclass);

ALTER TABLE ONLY public.saved_companies ALTER COLUMN id SET DEFAULT nextval('public.saved_companies_id_seq'::regclass);

ALTER TABLE ONLY public.students ALTER COLUMN id SET DEFAULT nextval('public.students_id_seq'::regclass);

ALTER TABLE ONLY public.admin_audit_log
    ADD CONSTRAINT admin_audit_log_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.admin_roles
    ADD CONSTRAINT admin_roles_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.admin_users
    ADD CONSTRAINT admin_users_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.application_journeys
    ADD CONSTRAINT application_journeys_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.companies
    ADD CONSTRAINT companies_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.interview_experiences
    ADD CONSTRAINT interview_experiences_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.interview_processes
    ADD CONSTRAINT interview_processes_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.round_attempts
    ADD CONSTRAINT round_attempts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.saved_companies
    ADD CONSTRAINT saved_companies_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.students
    ADD CONSTRAINT students_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.admin_users
    ADD CONSTRAINT uk2eg5twbr0r1j9t408cx615o87 UNIQUE (student_id);

ALTER TABLE ONLY public.companies
    ADD CONSTRAINT uk_50ygfritln653mnfhxucoy8up UNIQUE (name);

ALTER TABLE ONLY public.admin_roles
    ADD CONSTRAINT uk_5t1544ukncdkwghx1hax53ady UNIQUE (level);

ALTER TABLE ONLY public.students
    ADD CONSTRAINT uk_e2rndfrsx22acpq2ty1caeuyw UNIQUE (email);

ALTER TABLE ONLY public.students
    ADD CONSTRAINT uk_erkfos5w8aytws8m64up0hthg UNIQUE (anonymized_id);

ALTER TABLE ONLY public.interview_experiences
    ADD CONSTRAINT uk_i4gltb0mcd440xabcc30jr193 UNIQUE (attempt_id);

ALTER TABLE ONLY public.saved_companies
    ADD CONSTRAINT ukca1skfh4jxqwr4tm8t0wmkv6n UNIQUE (student_id, company_id);

ALTER TABLE ONLY public.interview_processes
    ADD CONSTRAINT ukmb0pvihrfxbeckncicbac9lcy UNIQUE (company_id, academic_year, semester);

CREATE INDEX idx_audit_action ON public.admin_audit_log USING btree (action);

CREATE INDEX idx_audit_admin ON public.admin_audit_log USING btree (admin_user_id);

CREATE INDEX idx_audit_target ON public.admin_audit_log USING btree (target_type, target_id);

CREATE INDEX idx_notifications_group ON public.notifications USING btree (recipient_group);

CREATE INDEX idx_notifications_student ON public.notifications USING btree (recipient_student_id);

ALTER TABLE ONLY public.admin_audit_log
    ADD CONSTRAINT fk2fe036c9x32v3an93dcac5nsf FOREIGN KEY (admin_user_id) REFERENCES public.admin_users(id);

ALTER TABLE ONLY public.admin_users
    ADD CONSTRAINT fk30kaanadc2biq8lhhaluxs0ff FOREIGN KEY (student_id) REFERENCES public.students(id);

ALTER TABLE ONLY public.application_journeys
    ADD CONSTRAINT fk9woycacruvb6qgkl9skx8fu4 FOREIGN KEY (process_id) REFERENCES public.interview_processes(id);

ALTER TABLE ONLY public.admin_role_permissions
    ADD CONSTRAINT fkc32vjrcfwvtoc4ftajfud5rb3 FOREIGN KEY (role_id) REFERENCES public.admin_roles(id);

ALTER TABLE ONLY public.interview_experiences
    ADD CONSTRAINT fkefp2ob8hjkbjt493gqw3tawca FOREIGN KEY (attempt_id) REFERENCES public.round_attempts(id);

ALTER TABLE ONLY public.admin_users
    ADD CONSTRAINT fkgxrwan8q9pu3gptew3vh6frjf FOREIGN KEY (role_id) REFERENCES public.admin_roles(id);

ALTER TABLE ONLY public.admin_users
    ADD CONSTRAINT fkiwtmxhb7u6nfd03y0xe36kjqf FOREIGN KEY (assigned_by) REFERENCES public.admin_users(id);

ALTER TABLE ONLY public.interview_processes
    ADD CONSTRAINT fkmkqhs754y20ykwbip8uf0t2ef FOREIGN KEY (company_id) REFERENCES public.companies(id);

ALTER TABLE ONLY public.round_attempts
    ADD CONSTRAINT fkmo6qfh1f1xttoxjir0diewi34 FOREIGN KEY (journey_id) REFERENCES public.application_journeys(id);

ALTER TABLE ONLY public.application_journeys
    ADD CONSTRAINT fks3wsxgh1ijbp1xo5ysa14p2gk FOREIGN KEY (student_id) REFERENCES public.students(id);

