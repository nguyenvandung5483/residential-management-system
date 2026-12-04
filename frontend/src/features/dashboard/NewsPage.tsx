import { useAuth } from '../auth/hooks/AuthProvider';
import { CommunityEventsSection } from './CommunityEventsSection';

export function NewsPage() {
  const { user } = useAuth();
  if (!user) return null;
  const isAdmin = user.role === 'ADMIN' || user.role === 'STAFF';
  return <CommunityEventsSection isAdmin={isAdmin} />;
}
