import { Suspense } from 'react';
import { Outlet } from 'react-router-dom';
import Sidebar from './Sidebar';
import Header from './Header';
import VerifyEmailBanner from './VerifyEmailBanner';

export default function AppLayout() {
  return (
    <div className="relative min-h-screen bg-black">
      <div className="app-backdrop" aria-hidden="true" />
      <Sidebar />
      <div className="relative z-10 mx-auto flex min-h-screen max-w-[1400px] flex-col gap-4 px-3 pt-3 pb-24 md:pl-24 md:pr-6 md:pt-4 md:pb-6">
        <Header />
        <VerifyEmailBanner />
        <main className="glass-sheet min-w-0 flex-1 rounded-[28px] p-4 md:p-8">
          {/* Pages load lazily; keep the header and rail on screen while one does */}
          <Suspense fallback={<div className="h-64 rounded-lg shimmer" aria-busy="true" aria-label="Loading" />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
    </div>
  );
}
