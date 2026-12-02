import { useState } from 'react';
import { motion } from 'framer-motion';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Loader2, Lock, Check } from 'lucide-react';
import api from '../lib/api';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export default function ResetPassword() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const navigate = useNavigate();

  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (password.length < 8) return setError('Password must be at least 8 characters.');
    if (password !== confirm) return setError('Passwords do not match.');

    setIsLoading(true);
    try {
      await api.post('/auth/reset-password', { token, newPassword: password });
      setDone(true);
      setTimeout(() => navigate('/login'), 2500);
    } catch {
      setError('This reset link is invalid or has expired. Please request a new one.');
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-neutral-50 dark:bg-neutral-950 p-4 relative overflow-hidden">
      <div className="absolute top-[-20%] left-[-10%] w-[500px] h-[500px] bg-blue-500/20 rounded-full blur-[120px]" />
      <div className="absolute bottom-[-20%] right-[-10%] w-[600px] h-[600px] bg-purple-500/20 rounded-full blur-[120px]" />

      <motion.div initial={{ opacity: 0, scale: 0.95 }} animate={{ opacity: 1, scale: 1 }} className="w-full max-w-[420px] z-10">
        <Card className="border-white/20 dark:border-neutral-800/50 shadow-2xl backdrop-blur-2xl bg-white/70 dark:bg-neutral-900/70 rounded-[2.5rem] p-6 md:p-10">
          <CardHeader className="space-y-3 text-center pb-8 pt-4 px-0">
            <CardTitle className="text-2xl font-extrabold tracking-tight text-neutral-900 dark:text-white">Set New Password</CardTitle>
            <CardDescription className="text-neutral-500 font-medium">Choose a strong password for your account.</CardDescription>
          </CardHeader>

          <CardContent className="px-0 pb-0">
            {!token ? (
              <div className="text-center space-y-4">
                <p className="text-sm text-red-500">This reset link is missing its token.</p>
                <Link to="/forgot-password" className="text-sm font-bold text-blue-600">Request a new link</Link>
              </div>
            ) : done ? (
              <div className="space-y-4 text-center">
                <div className="w-14 h-14 mx-auto rounded-full bg-emerald-100 dark:bg-emerald-900/30 flex items-center justify-center">
                  <Check className="text-emerald-600" size={28} />
                </div>
                <p className="text-sm text-neutral-600 dark:text-neutral-300">Password updated. Redirecting to login…</p>
              </div>
            ) : (
              <form onSubmit={handleSubmit} className="space-y-5">
                <div className="space-y-2">
                  <Label htmlFor="password" className="text-sm font-semibold">New Password</Label>
                  <div className="relative">
                    <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 text-neutral-400" size={18} />
                    <Input id="password" type="password" placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} required className="pl-11 h-12 text-sm rounded-2xl bg-white dark:bg-neutral-950" />
                  </div>
                </div>
                <div className="space-y-2">
                  <Label htmlFor="confirm" className="text-sm font-semibold">Confirm Password</Label>
                  <div className="relative">
                    <Lock className="absolute left-3.5 top-1/2 -translate-y-1/2 text-neutral-400" size={18} />
                    <Input id="confirm" type="password" placeholder="••••••••" value={confirm} onChange={(e) => setConfirm(e.target.value)} required className="pl-11 h-12 text-sm rounded-2xl bg-white dark:bg-neutral-950" />
                  </div>
                </div>
                {error && <p className="text-xs text-red-500 font-medium text-center bg-red-50 dark:bg-red-900/20 py-2 rounded-lg">{error}</p>}
                <Button type="submit" disabled={isLoading || !password || !confirm} className="w-full bg-blue-600 hover:bg-blue-700 text-white font-semibold h-12 rounded-2xl cursor-pointer">
                  {isLoading ? <Loader2 className="animate-spin" size={20} /> : 'Reset Password'}
                </Button>
              </form>
            )}
          </CardContent>
        </Card>
      </motion.div>
    </div>
  );
}