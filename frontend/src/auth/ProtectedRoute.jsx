import React, { useEffect } from 'react';
import { useAuth } from './AuthContext';
import { navigate } from '../navigation';

export function ProtectedRoute({ children }) {
  const { user, loading } = useAuth();
  useEffect(() => { if (!loading && !user) navigate('/login', true); }, [loading, user]);
  if (loading) return <p role="status">Restoring your session…</p>;
  return user ? children : null;
}

